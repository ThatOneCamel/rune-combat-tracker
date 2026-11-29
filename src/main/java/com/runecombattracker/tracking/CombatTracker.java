package com.runecombattracker.tracking;

import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import javax.inject.Singleton;

/**
 * Groups hits into encounters. An encounter opens on the first attributed hit and closes after
 * a stretch with none. Written from the client thread and read from the Swing thread.
 *
 * <p>With bosses only, an encounter without a boss is still metered but not listed. The latest one
 * is held aside so that it can be kept after all.
 */
@Singleton
public class CombatTracker
{
	public static final String UNATTRIBUTED_NAME = "Others";
	/** Ammunition leaves before its hit lands, so spending just before the first hit counts too. */
	static final long RESOURCE_LEAD_MS = 3600;
	/** Allows for spending noticed on the same game tick as the last hit. */
	static final long RESOURCE_TAIL_MS = 600;
	/** Two game ticks: how long after a death its last hits can still be reported. */
	static final long DEATH_GRACE_MS = 1200;

	/** Recent spending, which may belong to the open encounter or to one about to start. */
	private final List<ResourceUse> resources = new ArrayList<>();
	/** Spending up to this time already belongs to a finished encounter. */
	private long resourcesClaimedUntil = Long.MIN_VALUE;

	private final LinkedList<EncounterStats> history = new LinkedList<>();
	private final List<Hit> hits = new ArrayList<>();
	private final List<DotHit> dots = new ArrayList<>();
	private int shieldDamage;
	// Targets are individual creatures, so two with the same name are kept apart.
	/** Creatures the local player has hit in this encounter, with the index of the first such hit. */
	private final Map<Object, Integer> attacked = new IdentityHashMap<>();
	// What the clock goes by. Unlike the attacked creatures, these remember ones that have gone.
	/** Creatures the local player hit that have not died. */
	private final Set<Object> living = Collections.newSetFromMap(new IdentityHashMap<>());
	/** Creatures the local player hit that have died, with when. */
	private final Map<Object, Long> deaths = new IdentityHashMap<>();
	/** Those of the creatures hit that are bosses. */
	private final Set<Object> fightBosses = Collections.newSetFromMap(new IdentityHashMap<>());
	/** Whether a boss has been part of the open encounter. */
	private boolean bossFight;
	private boolean bossesOnly;
	/** The encounter that closed most recently, listed or not. */
	private EncounterStats lastFinished;
	/** The latest encounter left out of the list. */
	private EncounterStats hidden;
	/** Creatures someone else has hit. Outlives encounters, as their poison can too. */
	private final Set<Object> shared = Collections.newSetFromMap(new IdentityHashMap<>());
	/** Those of the attacked creatures that are bosses. */
	private final Set<Object> bosses = Collections.newSetFromMap(new IdentityHashMap<>());
	/** The last time a boss was holding the encounter open. */
	private long heldTime;
	private long nextId = 1;
	private long startTime;
	private long lastHitTime;
	private long endedAt;
	private boolean active;
	private int historyLimit = 25;
	private long revision;
	private EncounterStats cached;

	public synchronized void addHit(Hit hit)
	{
		if (hit.source == HitSource.UNATTRIBUTED)
		{
			// A bystander's damage only counts against something we are already fighting.
			if (!active || !isEngaged(hit.target))
			{
				return;
			}
		}
		else
		{
			if (!active)
			{
				active = true;
				startTime = hit.time;
				heldTime = hit.time;
				bossFight = false;
				forgetClock();
				hits.clear();
				dots.clear();
				shieldDamage = 0;
			}
			lastHitTime = hit.time;
		}

		hits.add(hit);
		changed();
	}

	/** Records spending. It never starts an encounter or keeps one open. */
	public synchronized void addResource(ResourceUse use)
	{
		if (active)
		{
			resources.add(use);
			changed();
		}
		else
		{
			resources.removeIf(old -> old.time < use.time - RESOURCE_LEAD_MS);
			resources.add(use);
		}
	}

	/** The local player hit this creature. Call after adding the hit. */
	public synchronized void markAttacked(Object creature)
	{
		if (active)
		{
			attacked.putIfAbsent(creature, hits.size() - 1);
			Long died = deaths.get(creature);
			// The killing blow can be reported just after the death. A hit well after it means the
			// creature was not finished, as when a boss changes phase.
			if (died == null || lastHitTime - died > DEATH_GRACE_MS)
			{
				deaths.remove(creature);
				living.add(creature);
			}
		}
	}

	/**
	 * A boss the local player attacked, which can hold the encounter open. Call after marking it
	 * attacked.
	 *
	 * <p>The first boss starts a fresh encounter at the player's first hit on it, so that whatever
	 * was fought just before is not counted with it.
	 *
	 * @return the encounter split off and closed by this call, or null
	 */
	public synchronized EncounterStats markBoss(Object creature)
	{
		if (!active)
		{
			return null;
		}
		bosses.add(creature);
		fightBosses.add(creature);
		return bossJoins(attacked.getOrDefault(creature, 0));
	}

	/**
	 * The hit just added was a party member's on a boss. It does not hold the encounter open.
	 *
	 * @return the encounter split off and closed by this call, or null
	 */
	public synchronized EncounterStats markBossHit()
	{
		return active ? bossJoins(hits.size() - 1) : null;
	}

	/**
	 * Marks as bosses any creatures attacked in this encounter that pass the test. For a sign that
	 * can appear after the first hit.
	 *
	 * @return the encounter split off and closed by this call, or null
	 */
	public synchronized EncounterStats markBossesAmongAttacked(Predicate<Object> isBoss)
	{
		List<Map.Entry<Object, Integer>> found = attacked.entrySet().stream()
			.filter(entry -> isBoss.test(entry.getKey()))
			.collect(Collectors.toList());
		if (found.isEmpty())
		{
			return null;
		}
		found.forEach(entry ->
		{
			bosses.add(entry.getKey());
			fightBosses.add(entry.getKey());
		});
		return bossJoins(found.stream().mapToInt(Map.Entry::getValue).min().getAsInt());
	}

	/** A creature died. Those the local player has not hit are ignored. */
	public synchronized void markDied(Object creature, long time)
	{
		if (active && living.remove(creature))
		{
			deaths.put(creature, time);
			changed();
		}
	}

	/** Whether finished encounters like this one go in the list and the logs. */
	public synchronized boolean isListed(EncounterStats encounter)
	{
		return encounter.boss || !bossesOnly;
	}

	public synchronized void setBossesOnly(boolean only)
	{
		if (bossesOnly != only)
		{
			bossesOnly = only;
			changed();
		}
	}

	/** The latest encounter left out of the list, or null. */
	public synchronized EncounterStats hidden()
	{
		return hidden;
	}

	/** Lists the hidden encounter after all. Returns it, or null if there was none. */
	public synchronized EncounterStats keepHidden()
	{
		EncounterStats kept = hidden;
		if (kept == null)
		{
			return null;
		}
		hidden = null;
		int position = 0;
		while (position < history.size() && history.get(position).id > kept.id)
		{
			position++;
		}
		history.add(position, kept);
		// Make room by dropping the oldest, but never the one just asked for.
		while (history.size() > historyLimit)
		{
			history.remove(history.getLast() == kept ? history.size() - 2 : history.size() - 1);
		}
		changed();
		return kept;
	}

	/** Someone else hit this creature, so damage over time on it may not be ours. */
	public synchronized void markShared(Object creature)
	{
		shared.add(creature);
	}

	/**
	 * Records damage over time if the local player has attacked the creature. It never starts an
	 * encounter or keeps one open.
	 *
	 * @param unsharedOnly also require that nobody else has been seen hitting the creature
	 */
	public synchronized void addDot(DotHit dot, Object creature, boolean unsharedOnly)
	{
		if (active && attacked.containsKey(creature) && !(unsharedOnly && shared.contains(creature)))
		{
			dots.add(dot);
			changed();
		}
	}

	/**
	 * Records damage to a boss's shield on a creature the local player has attacked. Whose it was is
	 * not known. Like damage over time, it never starts an encounter or keeps one open.
	 */
	public synchronized void addShieldDamage(int amount, Object creature)
	{
		if (active && amount > 0 && attacked.containsKey(creature))
		{
			shieldDamage += amount;
			changed();
		}
	}

	/** The creature has gone, and what was known about it with it. */
	public synchronized void forget(Object creature)
	{
		attacked.remove(creature);
		bosses.remove(creature);
		shared.remove(creature);
	}

	/** For a logout or world hop, which replaces every creature. */
	public synchronized void forgetAll()
	{
		attacked.clear();
		bosses.clear();
		shared.clear();
	}

	/** Closes the encounter if it has been idle too long. Returns it if this call closed it. */
	public synchronized EncounterStats expire(long now, long idleTimeoutMs)
	{
		return expire(now, idleTimeoutMs, boss -> false);
	}

	/**
	 * Closes the encounter if it has been idle too long. Time is not idle while a boss holds the
	 * encounter, so the timeout starts afresh once none does. Call often, such as every game tick.
	 *
	 * @param holding whether a boss is still alive and being fought
	 * @return the encounter if this call closed it
	 */
	public synchronized EncounterStats expire(long now, long idleTimeoutMs, Predicate<Object> holding)
	{
		if (!active)
		{
			return null;
		}
		if (bosses.stream().anyMatch(holding))
		{
			heldTime = now;
			return null;
		}
		return now - Math.max(lastHitTime, heldTime) >= idleTimeoutMs ? end(now) : null;
	}

	/**
	 * Closes the current encounter. If what was being fought died, the fight time ends there.
	 * Otherwise it runs to now, including any wait for the idle timeout.
	 *
	 * @return the encounter, or null if none was open
	 */
	public synchronized EncounterStats end(long now)
	{
		if (!active)
		{
			return null;
		}
		active = false;
		endedAt = now;
		long killed = killedAt();
		long countedUntil = killed > 0 ? killed : Math.max(now, lastHitTime);
		EncounterStats finished = EncounterStats.of(nextId++, startTime, countedUntil, 0, false, hits, dots,
			encounterResources(lastHitTime), shieldDamage, bossFight);
		file(finished, lastHitTime);
		hits.clear();
		dots.clear();
		attacked.clear();
		bosses.clear();
		changed();
		return finished;
	}

	/** The open encounter, or null. */
	public synchronized EncounterStats current()
	{
		if (!active)
		{
			return null;
		}
		if (cached == null)
		{
			cached = EncounterStats.of(nextId, startTime, lastHitTime, killedAt(), true, hits, dots,
				encounterResources(lastHitTime), shieldDamage, bossFight);
		}
		return cached;
	}

	/** The open encounter, otherwise the most recently finished one, otherwise null. */
	public synchronized EncounterStats latest()
	{
		return active ? current() : lastFinished;
	}

	/** When the most recent encounter closed. */
	public synchronized long endedAt()
	{
		return endedAt;
	}

	/** Open encounter first, then finished ones from newest to oldest. */
	public synchronized List<EncounterStats> encounters()
	{
		List<EncounterStats> all = new ArrayList<>(history);
		if (active && (bossFight || !bossesOnly))
		{
			all.add(0, current());
		}
		return all;
	}

	public synchronized void clear()
	{
		active = false;
		hits.clear();
		dots.clear();
		attacked.clear();
		bosses.clear();
		resources.clear();
		history.clear();
		lastFinished = null;
		hidden = null;
		forgetClock();
		changed();
	}

	public synchronized void setHistoryLimit(int limit)
	{
		historyLimit = Math.max(1, limit);
		trim();
	}

	/** Changes whenever the encounter data does. */
	public synchronized long revision()
	{
		return revision;
	}

	/**
	 * When the fight was won, or zero if it has not been. In a boss fight that is when every boss
	 * hit has died, whatever adds remain; otherwise when everything hit has died. Never earlier
	 * than the last hit.
	 */
	private long killedAt()
	{
		Set<Object> toKill = fightBosses;
		if (toKill.isEmpty())
		{
			if (!living.isEmpty() || deaths.isEmpty())
			{
				return 0;
			}
			toKill = deaths.keySet();
		}
		long last = lastHitTime;
		for (Object creature : toKill)
		{
			Long died = deaths.get(creature);
			if (died == null)
			{
				return 0;
			}
			last = Math.max(last, died);
		}
		return last;
	}

	private void forgetClock()
	{
		living.clear();
		deaths.clear();
		fightBosses.clear();
	}

	/** Lists a closed encounter or holds it aside, and gives it its share of the spending. */
	private void file(EncounterStats finished, long finalHitTime)
	{
		resourcesClaimedUntil = finalHitTime + RESOURCE_TAIL_MS;
		resources.removeIf(use -> use.time <= resourcesClaimedUntil);
		lastFinished = finished;
		if (isListed(finished))
		{
			history.addFirst(finished);
			trim();
		}
		else
		{
			hidden = finished;
		}
	}

	/**
	 * A boss has joined the open encounter with the hit at this index. If it is the first, the hits
	 * before it are closed off as an encounter of their own, which is returned.
	 */
	private EncounterStats bossJoins(int index)
	{
		if (bossFight)
		{
			return null;
		}
		bossFight = true;
		List<Hit> before = new ArrayList<>(hits.subList(0, index));
		long finalHitTime = before.stream()
			.filter(h -> h.source != HitSource.UNATTRIBUTED)
			.mapToLong(h -> h.time)
			.max()
			.orElse(Long.MIN_VALUE);
		if (finalHitTime == Long.MIN_VALUE)
		{
			changed();
			return null;
		}

		long splitTime = hits.get(index).time;
		List<DotHit> dotsBefore = dots.stream().filter(d -> d.time < splitTime).collect(Collectors.toList());
		// Shields belong to bosses, so any shield damage stays with the boss.
		EncounterStats split = EncounterStats.of(nextId++, startTime, finalHitTime, 0, false, before, dotsBefore,
			encounterResources(finalHitTime), 0, false);
		file(split, finalHitTime);

		hits.subList(0, index).clear();
		dots.removeAll(dotsBefore);
		// Creatures only hit before the split must be hit again to belong to this encounter.
		attacked.values().removeIf(first -> first < index);
		attacked.replaceAll((creature, first) -> first - index);
		living.removeIf(creature -> !attacked.containsKey(creature));
		deaths.keySet().removeIf(creature -> !attacked.containsKey(creature));
		startTime = splitTime;
		heldTime = splitTime;
		changed();
		return split;
	}

	/** Spending from just before the first hit through to the last. */
	private List<ResourceUse> encounterResources(long finalHitTime)
	{
		long from = Math.max(startTime - RESOURCE_LEAD_MS, resourcesClaimedUntil + 1);
		long to = finalHitTime + RESOURCE_TAIL_MS;
		return resources.stream()
			.filter(use -> use.time >= from && use.time <= to)
			.collect(Collectors.toList());
	}

	private boolean isEngaged(String target)
	{
		return hits.stream().anyMatch(h -> h.source != HitSource.UNATTRIBUTED && h.target.equals(target));
	}

	private void trim()
	{
		while (history.size() > historyLimit)
		{
			history.removeLast();
			changed();
		}
	}

	private void changed()
	{
		cached = null;
		revision++;
	}
}
