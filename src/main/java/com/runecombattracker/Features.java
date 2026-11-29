package com.runecombattracker;

/** Features that are built but held back from release. */
public final class Features
{
	/**
	 * Everything about other players. Party sharing has not been tested with a second player.
	 * While off, nothing is sent or received, no other player's damage is shown, and what only
	 * matters with more than one player is left off the screen. To turn it on, set this to true,
	 * give the party settings their section back, remove {@code hidden = true} from the settings
	 * that have it for this reason, and restore the damage share corner choice in CellStat.
	 */
	public static final boolean MULTIPLAYER = false;

	/**
	 * Offensive prayer uptime only recognises two attacks so far. While off, attacks are not
	 * counted, so nothing about uptime is shown, and its setting is hidden.
	 */
	public static final boolean PRAYER_UPTIME = false;

	private Features()
	{
	}
}
