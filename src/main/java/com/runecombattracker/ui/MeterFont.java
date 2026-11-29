package com.runecombattracker.ui;

public enum MeterFont
{
	/** The game's pixel font. Always drawn at its own size, so it stays sharp. */
	RUNESCAPE("RuneScape"),
	/** A system font that grows and shrinks with the meter. */
	SMOOTH("Segoe UI");

	private final String label;

	MeterFont(String label)
	{
		this.label = label;
	}

	@Override
	public String toString()
	{
		return label;
	}
}
