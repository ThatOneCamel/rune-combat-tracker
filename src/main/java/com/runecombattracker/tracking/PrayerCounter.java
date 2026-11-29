package com.runecombattracker.tracking;

/** Turns a stream of prayer point levels into changes. */
public class PrayerCounter
{
	private static final int UNKNOWN = -1;

	private int level = UNKNOWN;

	/** Returns the change since the last level, or zero for the first one seen. */
	public int update(int newLevel)
	{
		int change = level == UNKNOWN ? 0 : newLevel - level;
		level = newLevel;
		return change;
	}

	/** For a login or world hop, so the next level is not read as a change. */
	public void reset()
	{
		level = UNKNOWN;
	}
}
