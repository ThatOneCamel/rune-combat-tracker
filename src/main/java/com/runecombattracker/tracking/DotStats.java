package com.runecombattracker.tracking;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * An encounter's damage over time. It is kept apart from every player's damage, DPS, swings and
 * max hit. Read-only once built.
 */
public final class DotStats
{
	/** One kind of damage over time on one target. */
	public static final class Source
	{
		public final String target;
		public final DotType type;
		private int damage;
		private int ticks;

		private Source(String target, DotType type)
		{
			this.target = target;
			this.type = type;
		}

		public int getDamage()
		{
			return damage;
		}

		public int getTicks()
		{
			return ticks;
		}
	}

	public final int total;
	public final double dps;
	/** Only the kinds that did damage. */
	public final Map<DotType, Integer> byType;
	/** Highest damage first. */
	public final List<Source> sources;
	public final List<DotHit> hits;

	DotStats(List<DotHit> dots, long divisorMs)
	{
		int sum = 0;
		Map<DotType, Integer> types = new EnumMap<>(DotType.class);
		Map<String, Source> bySource = new LinkedHashMap<>();
		for (DotHit dot : dots)
		{
			sum += dot.amount;
			types.merge(dot.type, dot.amount, Integer::sum);
			Source source = bySource.computeIfAbsent(dot.type + "|" + dot.target,
				key -> new Source(dot.target, dot.type));
			source.damage += dot.amount;
			source.ticks++;
		}
		total = sum;
		dps = sum * 1000.0 / divisorMs;
		byType = Collections.unmodifiableMap(types);
		List<Source> sorted = new ArrayList<>(bySource.values());
		sorted.sort(Comparator.comparingInt(Source::getDamage).reversed());
		sources = Collections.unmodifiableList(sorted);
		hits = Collections.unmodifiableList(new ArrayList<>(dots));
	}
}
