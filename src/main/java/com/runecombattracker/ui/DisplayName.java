package com.runecombattracker.ui;

/** Holds the custom display name to the same limits as a username. */
public final class DisplayName
{
	public static final int MAX_LENGTH = 12;

	private DisplayName()
	{
	}

	/**
	 * Drops line breaks and anything else but letters, numbers, spaces, hyphens and underscores,
	 * then cuts the result to length. Empty means there is no custom name.
	 */
	public static String clean(String name)
	{
		String allowed = name.replace(' ', ' ').replaceAll("[^A-Za-z0-9 _-]", "").trim();
		return allowed.length() > MAX_LENGTH ? allowed.substring(0, MAX_LENGTH).trim() : allowed;
	}
}
