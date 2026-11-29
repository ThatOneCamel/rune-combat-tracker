package com.runecombattracker.ui;

/** How the Encounter bar and player cells line up when one is wider than the other. */
public enum MeterAlignment
{
	LEFT("Left"),
	CENTER("Centre"),
	RIGHT("Right");

	private final String label;

	MeterAlignment(String label)
	{
		this.label = label;
	}

	/** Where something this narrow starts within the full width. */
	int offset(int fullWidth, int width)
	{
		switch (this)
		{
			case LEFT:
				return 0;
			case RIGHT:
				return fullWidth - width;
			default:
				return (fullWidth - width) / 2;
		}
	}

	@Override
	public String toString()
	{
		return label;
	}
}
