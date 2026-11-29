package com.runecombattracker.tracking;

/** Something of the local player's timed by their attacks: spending, or an attack itself. */
public final class ResourceUse
{
	public enum Kind
	{
		PRAYER_LOST, PRAYER_RESTORED, AMMO_USED, ATTACK
	}

	public final long time;
	public final Kind kind;
	public final int amount;
	/** The ammunition's name, or empty for prayer. */
	public final String item;
	/** Set for attacks only, whose amount is 1 if prayed and 0 if not. */
	public final AttackStyle style;

	private ResourceUse(long time, Kind kind, int amount, String item)
	{
		this(time, kind, amount, item, null);
	}

	private ResourceUse(long time, Kind kind, int amount, String item, AttackStyle style)
	{
		this.style = style;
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

	/** @param prayed whether an offensive prayer for the style was on */
	public static ResourceUse attack(long time, AttackStyle style, boolean prayed)
	{
		return new ResourceUse(time, Kind.ATTACK, prayed ? 1 : 0, "", style);
	}

	public static ResourceUse ammo(long time, String item, int count)
	{
		return new ResourceUse(time, Kind.AMMO_USED, count, item);
	}
}
