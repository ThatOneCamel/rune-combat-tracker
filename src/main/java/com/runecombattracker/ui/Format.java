package com.runecombattracker.ui;

import java.util.Locale;

final class Format
{
	private Format()
	{
	}

	/** m:ss, or h:mm:ss past an hour. */
	static String duration(long millis)
	{
		long seconds = millis / 1000;
		return seconds >= 3600
			? String.format("%d:%02d:%02d", seconds / 3600, seconds / 60 % 60, seconds % 60)
			: String.format("%d:%02d", seconds / 60, seconds % 60);
	}

	static String dps(double value)
	{
		return String.format(Locale.US, "%.2f", value);
	}

	static String decimal(double value)
	{
		return String.format(Locale.US, "%.1f", value);
	}

	static String number(int value)
	{
		return String.format(Locale.US, "%,d", value);
	}

	static String percent(double fraction)
	{
		return Math.round(fraction * 100) + "%";
	}
}
