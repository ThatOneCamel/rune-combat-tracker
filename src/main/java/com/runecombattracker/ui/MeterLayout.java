package com.runecombattracker.ui;

public enum MeterLayout
{
	HORIZONTAL("Horizontal"),
	VERTICAL("Vertical");

	private final String label;

	MeterLayout(String label)
	{
		this.label = label;
	}

	@Override
	public String toString()
	{
		return label;
	}
}
