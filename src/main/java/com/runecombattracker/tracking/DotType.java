package com.runecombattracker.tracking;

/** The kinds of damage over time that are tracked. */
public enum DotType
{
	POISON("Poison"),
	VENOM("Venom"),
	BURN("Burn");

	private final String label;

	DotType(String label)
	{
		this.label = label;
	}

	@Override
	public String toString()
	{
		return label;
	}
}
