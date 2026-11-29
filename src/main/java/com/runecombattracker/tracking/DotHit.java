package com.runecombattracker.tracking;

/** One poison, venom or burn hitsplat. The game does not say who caused it. */
public final class DotHit
{
	public final long time;
	public final String target;
	public final DotType type;
	public final int amount;

	public DotHit(long time, String target, DotType type, int amount)
	{
		this.time = time;
		this.target = target;
		this.type = type;
		this.amount = amount;
	}
}
