package com.runecombattracker.tracking;

import java.util.Collections;
import java.util.HashMap;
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
	 * The fight time that DPS is worked out over. While open it runs from the first hit to
	 * the last. Once closed it runs to when the fight ended, see {@link CombatTracker#end}.
	 */
	public final long durationMs;
	/** When an open encounter's clock stopped because what was being fought died, or zero. */
	private final long clockStoppedAt;
	public final int totalDamage;
	public final double dps;
	public final int maxHit;
	public final PlayerStats player;
	/** Poison, venom and burn. Not part of any other total. */
	public final DotStats dot;
	/** What the local player spent. */
	public final ResourceStats resources;
	/** Whether a boss was part of it. */
	public final boolean boss;
	/** Damage to a boss's shield. Not part of any other total. */
	public final int shieldDamage;

	private EncounterStats(long id, long startTime, long countedUntil, long clockStoppedAt, boolean active,
		String title, PlayerStats player, DotStats dot, ResourceStats resources, int shieldDamage, boolean boss)
	{
		this.boss = boss;
		this.shieldDamage = shieldDamage;
		this.resources = resources;
		this.dot = dot;
		this.id = id;
		this.startTime = startTime;
		this.active = active;
		this.title = title;
		this.durationMs = countedUntil - startTime;
		this.clockStoppedAt = clockStoppedAt;
		this.player = player;
		this.totalDamage = player.getDamage();
		this.dps = player.getDps();
		this.maxHit = player.getMaxHit();
	}

	/**
	 * @param countedUntil the end of the fight time
	 * @param clockStoppedAt for an open encounter, when its clock stopped, or zero while it runs
	 * @param hits never empty
	 */
	static EncounterStats of(long id, long startTime, long countedUntil, long clockStoppedAt, boolean active,
		List<Hit> hits, List<DotHit> dots, List<ResourceUse> uses, int shieldDamage, boolean boss)
	{
		PlayerStats player = new PlayerStats(hits.get(0).player);
		Map<String, Integer> targetDamage = new HashMap<>();
		String title = "";
		long recentCutoff = countedUntil - RECENT_WINDOW_MS;

		for (Hit hit : hits)
		{
			player.add(hit, recentCutoff);
			int onTarget = targetDamage.merge(hit.target, hit.amount, Integer::sum);
			if (title.isEmpty() || onTarget > targetDamage.get(title))
			{
				title = hit.target;
			}
		}

		long divisor = Math.max(countedUntil - startTime, MIN_DURATION_MS);
		player.finish(divisor, RECENT_WINDOW_MS);

		return new EncounterStats(id, startTime, countedUntil, clockStoppedAt, active,
			BossList.fightName(targetDamage.keySet(), title), player, new DotStats(dots, divisor),
			new ResourceStats(uses, divisor), shieldDamage, boss);
	}

	/** An empty meter for when there is no fight to show. */
	public static EncounterStats idle(String playerName)
	{
		PlayerStats player = new PlayerStats(playerName);
		player.finish(MIN_DURATION_MS, RECENT_WINDOW_MS);
		return new EncounterStats(IDLE_ID, 0, 0, 0, false, "No fight yet", player,
			new DotStats(Collections.emptyList(), MIN_DURATION_MS),
			new ResourceStats(Collections.emptyList(), 0), 0, false);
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
}
