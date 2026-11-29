package com.runecombattracker.tracking;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** What the local player spent during an encounter. Read-only once built. */
public final class ResourceStats
{
	/** A per-minute rate from a shorter fight than this says very little. */
	public static final long MIN_RATE_DURATION_MS = 30_000;

	/** Every drop in prayer points, including any drained by monsters. */
	public final int prayerLost;
	public final int prayerRestored;
	/** Zero if the fight was too short for a rate. */
	public final double prayerLostPerMinute;
	/** Count by item name, most used first. */
	public final Map<String, Integer> ammo;

	ResourceStats(List<ResourceUse> uses, long durationMs)
	{
		int lost = 0;
		int restored = 0;
		Map<String, Integer> counts = new HashMap<>();
		for (ResourceUse use : uses)
		{
			switch (use.kind)
			{
				case PRAYER_LOST:
					lost += use.amount;
					break;
				case PRAYER_RESTORED:
					restored += use.amount;
					break;
				case AMMO_USED:
					counts.merge(use.item, use.amount, Integer::sum);
					break;
				default:
					// Attacks are not spending.
					break;
			}
		}
		prayerLost = lost;
		prayerRestored = restored;
		prayerLostPerMinute = durationMs < MIN_RATE_DURATION_MS ? 0 : lost * 60_000.0 / durationMs;

		List<Map.Entry<String, Integer>> sorted = new ArrayList<>(counts.entrySet());
		sorted.sort(Map.Entry.<String, Integer>comparingByValue(Comparator.reverseOrder())
			.thenComparing(Map.Entry.comparingByKey()));
		Map<String, Integer> ordered = new LinkedHashMap<>();
		sorted.forEach(e -> ordered.put(e.getKey(), e.getValue()));
		ammo = Collections.unmodifiableMap(ordered);
	}

	public boolean isEmpty()
	{
		return prayerLost == 0 && prayerRestored == 0 && ammo.isEmpty();
	}
}
