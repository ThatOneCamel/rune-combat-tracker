package com.runecombattracker.tracking;

public final class TargetStats
{
	public final String name;
	int damage;
	int swings;
	int maxHit;

	TargetStats(String name)
	{
		this.name = name;
	}

	public int getDamage()
	{
		return damage;
	}

	public int getSwings()
	{
		return swings;
	}

	public int getMaxHit()
	{
		return maxHit;
	}
}
