package com.runecombattracker.ui;

import com.runecombattracker.tracking.PlayerStats;
import java.util.function.Function;

/** Something that can be shown in a bottom corner of a player cell. */
public enum CellStat
{
	NONE("Nothing", "", "", "", p -> ""),
	MAX_HIT("Highest hit", "Top", "top", "000", p -> Integer.toString(p.getMaxHit())),
	SWINGS("Swings", "Sw", "sw", "0000", p -> Integer.toString(p.getSwings())),
	ACCURACY("Accuracy", "Acc", "acc", "100%", p -> Format.percent(p.getAccuracy())),
	AVERAGE_HIT("Average hit", "Avg", "avg", "00.0", p -> Format.decimal(p.getAverageHit())),
	DAMAGE("Damage", "Dmg", "dmg", "00,000", p -> Format.number(p.getDamage())),
	ZERO_HITS("Zero hits", "Zero", "zero", "0000", p -> Integer.toString(p.getZeroHits())),
	RECENT_DPS("Last 60s DPS", "60s", "60s", "00.00", p -> Format.dps(p.getRecentDps()));

	private final String label;
	/** Written before the value in the left corner. */
	final String prefix;
	/** Written after the value in the right corner. */
	final String suffix;
	/** A typical widest value, so cells do not change width as numbers grow. */
	final String widest;
	private final Function<PlayerStats, String> value;

	CellStat(String label, String prefix, String suffix, String widest, Function<PlayerStats, String> value)
	{
		this.label = label;
		this.prefix = prefix;
		this.suffix = suffix;
		this.widest = widest;
		this.value = value;
	}

	String value(PlayerStats player)
	{
		return value.apply(player);
	}

	/** The name shown in the config dropdown. */
	@Override
	public String toString()
	{
		return label;
	}
}
