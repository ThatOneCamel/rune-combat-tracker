package com.runecombattracker.tracking;

/** One damage hitsplat. A zero amount is a swing that dealt no damage. */
public final class Hit
{
	public final long time;
	public final String player;
	public final String target;
	public final int amount;
	public final HitSource source;
	/** The game marked this as a roll of the attacker's max hit. */
	public final boolean maxRoll;

	public Hit(long time, String player, String target, int amount, HitSource source)
	{
		this(time, player, target, amount, source, false);
	}

	public Hit(long time, String player, String target, int amount, HitSource source, boolean maxRoll)
	{
		this.maxRoll = maxRoll;
		this.time = time;
		this.player = player;
		this.target = target;
		this.amount = amount;
		this.source = source;
	}
}
