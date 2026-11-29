package com.runecombattracker.tracking;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Immutable snapshot of an encounter, safe to read from any thread. */
public final class EncounterStats
{
	/** Floor for DPS division, so an opening hit is not divided by zero. Four game ticks. */
	public static final long MIN_DURATION_MS = 2400;
	public static final long RECENT_WINDOW_MS = 60_000;
	/** Real encounters are numbered from one. */
	private static final long IDLE_ID = 0;

	public final long id;
	public final long startTime;
	public final boolean active;
	/** The target that took the most damage, or the shared name of a boss made of several. */
	public final String title;
	/**
	 * The fight time that DPS is worked out over. While open it runs from the first attributed hit to
	 * the last. Once closed it runs to when the fight ended, see {@link CombatTracker#end}.
	 */
	public final long durationMs;
	/** When an open encounter's clock stopped because what was being fought died, or zero. */
	private final long clockStoppedAt;
	public final int totalDamage;
	public final double dps;
	public final int maxHit;
	public final String maxHitPlayer;
	/** Highest damage first; the unattributed row, if any, is last. */
	public final List<PlayerStats> players;
	/** Poison, venom and burn. Not part of any other total. */
	public final DotStats dot;
	/** What the local player spent. */
	public final ResourceStats resources;
	/** The local player's offensive prayer uptime. */
	public final PrayerUptime uptime;
	/** Whether a boss was part of it. */
	public final boolean boss;
	/** Damage to a boss's shield. Not part of any other total. */
	public final int shieldDamage;

	private EncounterStats(long id, long startTime, long countedUntil, long clockStoppedAt, boolean active,
		String title, int totalDamage, int maxHit, String maxHitPlayer, List<PlayerStats> players, DotStats dot,
		ResourceStats resources, int shieldDamage, PrayerUptime uptime, boolean boss)
	{
		this.boss = boss;
		this.uptime = uptime;
		this.shieldDamage = shieldDamage;
		this.resources = resources;
		this.dot = dot;
		this.id = id;
		this.startTime = startTime;
		this.active = active;
		this.title = title;
		this.durationMs = countedUntil - startTime;
		this.clockStoppedAt = clockStoppedAt;
		this.totalDamage = totalDamage;
		this.dps = totalDamage * 1000.0 / Math.max(durationMs, MIN_DURATION_MS);
		this.maxHit = maxHit;
		this.maxHitPlayer = maxHitPlayer;
		this.players = Collections.unmodifiableList(players);
	}

	/**
	 * @param countedUntil the end of the fight time
	 * @param clockStoppedAt for an open encounter, when its clock stopped, or zero while it runs
	 */
	static EncounterStats of(long id, long startTime, long countedUntil, long clockStoppedAt, boolean active,
		List<Hit> hits,
		List<DotHit> dots, List<ResourceUse> uses, int shieldDamage,
		boolean boss)
	{
		// Once party members report their own hits, those same hits also show up here as
		// unattributed, so the unattributed row would count them twice.
		boolean hasParty = hits.stream().anyMatch(h -> h.source == HitSource.PARTY);

		Map<String, PlayerStats> byPlayer = new LinkedHashMap<>();
		Map<String, Integer> targetDamage = new HashMap<>();
		String title = "";
		int total = 0;
		int max = 0;
		String maxPlayer = "";
		long recentCutoff = countedUntil - RECENT_WINDOW_MS;

		for (Hit hit : hits)
		{
			if (hit.source == HitSource.UNATTRIBUTED && hasParty)
			{
				continue;
			}

			byPlayer.computeIfAbsent(hit.player, n -> new PlayerStats(n, hit.source)).add(hit, recentCutoff);

			if (hit.source == HitSource.UNATTRIBUTED)
			{
				continue;
			}

			total += hit.amount;
			if (hit.amount > max)
			{
				max = hit.amount;
				maxPlayer = hit.player;
			}

			int onTarget = targetDamage.merge(hit.target, hit.amount, Integer::sum);
			if (title.isEmpty() || onTarget > targetDamage.get(title))
			{
				title = hit.target;
			}
		}

		long divisor = Math.max(countedUntil - startTime, MIN_DURATION_MS);
		List<PlayerStats> players = new ArrayList<>(byPlayer.values());
		for (PlayerStats player : players)
		{
			player.finish(divisor, RECENT_WINDOW_MS, total);
		}
		players.sort(Comparator.comparing(PlayerStats::isUnattributed)
			.thenComparing(Comparator.comparingInt(PlayerStats::getDamage).reversed()));

		return new EncounterStats(id, startTime, countedUntil, clockStoppedAt, active,
			BossList.fightName(targetDamage.keySet(), title), total, max, maxPlayer, players,
			new DotStats(dots, divisor),
			new ResourceStats(uses, divisor), shieldDamage,
			new PrayerUptime(uses), boss);
	}

	/** An empty meter for when there is no fight to show. */
	public static EncounterStats idle(String playerName)
	{
		PlayerStats player = new PlayerStats(playerName, HitSource.SELF);
		player.finish(MIN_DURATION_MS, RECENT_WINDOW_MS, 0);
		List<PlayerStats> players = new ArrayList<>();
		players.add(player);
		return new EncounterStats(IDLE_ID, 0, 0, 0, false, "No fight yet", 0, 0, "", players,
			new DotStats(Collections.emptyList(), MIN_DURATION_MS),
			new ResourceStats(Collections.emptyList(), 0), 0, new PrayerUptime(Collections.emptyList()), false);
	}

	/**
	 * The fight time to show. An open encounter's clock keeps running between hits until what is
	 * being fought dies.
	 */
	public long elapsedMs(long now)
	{
		if (!active)
		{
			return durationMs;
		}
		long until = clockStoppedAt > 0 ? clockStoppedAt : now;
		return Math.max(durationMs, until - startTime);
	}

	/** Whether this stands for no fight at all. */
	public boolean isIdle()
	{
		return id == IDLE_ID;
	}

	public PlayerStats player(String name)
	{
		for (PlayerStats player : players)
		{
			if (player.name.equals(name))
			{
				return player;
			}
		}
		return null;
	}
}
