package com.runecombattracker.tracking;

import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * How many of the local player's recognised attacks were made with an offensive prayer for their
 * style. Read-only once built.
 */
public final class PrayerUptime
{
	public static final class Count
	{
		private int prayed;
		private int attacks;

		private void add(boolean wasPrayed)
		{
			attacks++;
			if (wasPrayed)
			{
				prayed++;
			}
		}

		public int getPrayed()
		{
			return prayed;
		}

		public int getAttacks()
		{
			return attacks;
		}

		/** Fraction of attacks that were prayed. */
		public double getRate()
		{
			return attacks == 0 ? 0 : (double) prayed / attacks;
		}
	}

	public final Count total = new Count();
	/** Only the styles that were used. */
	public final Map<AttackStyle, Count> byStyle;

	PrayerUptime(List<ResourceUse> uses)
	{
		Map<AttackStyle, Count> styles = new EnumMap<>(AttackStyle.class);
		for (ResourceUse use : uses)
		{
			if (use.kind == ResourceUse.Kind.ATTACK)
			{
				boolean prayed = use.amount > 0;
				total.add(prayed);
				styles.computeIfAbsent(use.style, style -> new Count()).add(prayed);
			}
		}
		byStyle = Collections.unmodifiableMap(styles);
	}

	public boolean isEmpty()
	{
		return total.attacks == 0;
	}
}
