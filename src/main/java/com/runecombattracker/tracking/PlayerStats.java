package com.runecombattracker.tracking;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Totals for one player in one encounter. Read-only once built. */
public final class PlayerStats
{
	public final String name;
	public final HitSource source;

	private int damage;
	private int swings;
	private int zeroHits;
	private int maxRolls;
	private int maxHit;
	private String maxHitTarget = "";
	private int recentDamage;
	private double dps;
	private double recentDps;
	private double share;
	private final List<Hit> hits = new ArrayList<>();
	private final Map<String, TargetStats> targetMap = new LinkedHashMap<>();
	private List<TargetStats> targets = Collections.emptyList();

	PlayerStats(String name, HitSource source)
	{
		this.name = name;
		this.source = source;
	}

	void add(Hit hit, long recentCutoff)
	{
		hits.add(hit);
		swings++;
		damage += hit.amount;
		if (hit.amount == 0)
		{
			zeroHits++;
		}
		if (hit.maxRoll)
		{
			maxRolls++;
		}
		if (hit.amount > maxHit)
		{
			maxHit = hit.amount;
			maxHitTarget = hit.target;
		}
		if (hit.time >= recentCutoff)
		{
			recentDamage += hit.amount;
		}

		TargetStats target = targetMap.computeIfAbsent(hit.target, TargetStats::new);
		target.swings++;
		target.damage += hit.amount;
		target.maxHit = Math.max(target.maxHit, hit.amount);
	}

	void finish(long durationMs, long recentWindowMs, int encounterDamage)
	{
		dps = damage * 1000.0 / durationMs;
		recentDps = recentDamage * 1000.0 / Math.min(durationMs, recentWindowMs);
		share = source == HitSource.UNATTRIBUTED || encounterDamage == 0 ? 0 : (double) damage / encounterDamage;
		List<TargetStats> sorted = new ArrayList<>(targetMap.values());
		sorted.sort(Comparator.comparingInt(TargetStats::getDamage).reversed());
		targets = Collections.unmodifiableList(sorted);
	}

	public int getDamage()
	{
		return damage;
	}

	/** Every damage hitsplat, including zeroes. */
	public int getSwings()
	{
		return swings;
	}

	public int getZeroHits()
	{
		return zeroHits;
	}

	/** Swings the game marked as a max hit. */
	public int getMaxRolls()
	{
		return maxRolls;
	}

	/** Fraction of swings that were max hits. */
	public double getMaxRollRate()
	{
		return swings == 0 ? 0 : (double) maxRolls / swings;
	}

	/** Fraction of swings that dealt damage. */
	public double getAccuracy()
	{
		return swings == 0 ? 0 : (double) (swings - zeroHits) / swings;
	}

	/** Mean damage over all swings, zeroes included. */
	public double getAverageHit()
	{
		return swings == 0 ? 0 : (double) damage / swings;
	}

	public int getMaxHit()
	{
		return maxHit;
	}

	public String getMaxHitTarget()
	{
		return maxHitTarget;
	}

	public double getDps()
	{
		return dps;
	}

	/** DPS over the last minute of the encounter. */
	public double getRecentDps()
	{
		return recentDps;
	}

	/** Fraction of the encounter's attributed damage. */
	public double getShare()
	{
		return share;
	}

	public boolean isSelf()
	{
		return source == HitSource.SELF;
	}

	public boolean isUnattributed()
	{
		return source == HitSource.UNATTRIBUTED;
	}

	public List<Hit> getHits()
	{
		return Collections.unmodifiableList(hits);
	}

	public List<TargetStats> getTargets()
	{
		return targets;
	}
}
