package com.runecombattracker.tracking;

/** One of the local player's damage hitsplats. A zero amount is a swing that dealt no damage. */
public final class Hit
{
	public final long time;
	public final String player;
	public final String target;
	public final int amount;
	/** The game marked this as a roll of the attacker's max hit. */
	public final boolean maxRoll;

	public Hit(long time, String player, String target, int amount)
	{
		this(time, player, target, amount, false);
	}

	public Hit(long time, String player, String target, int amount, boolean maxRoll)
	{
		this.maxRoll = maxRoll;
		this.time = time;
		this.player = player;
		this.target = target;
		this.amount = amount;
	}
}
