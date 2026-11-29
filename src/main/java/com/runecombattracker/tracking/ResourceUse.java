package com.runecombattracker.tracking;

/** One change to the local player's prayer points or ammunition. */
public final class ResourceUse
{
	public enum Kind
	{
		PRAYER_LOST, PRAYER_RESTORED, AMMO_USED
	}

	public final long time;
	public final Kind kind;
	public final int amount;
	/** The ammunition's name, or empty for prayer. */
	public final String item;

	private ResourceUse(long time, Kind kind, int amount, String item)
	{
		this.time = time;
		this.kind = kind;
		this.amount = amount;
		this.item = item;
	}

	public static ResourceUse prayerLost(long time, int points)
	{
		return new ResourceUse(time, Kind.PRAYER_LOST, points, "");
	}

	public static ResourceUse prayerRestored(long time, int points)
	{
		return new ResourceUse(time, Kind.PRAYER_RESTORED, points, "");
	}

	public static ResourceUse ammo(long time, String item, int count)
	{
		return new ResourceUse(time, Kind.AMMO_USED, count, item);
	}
}
