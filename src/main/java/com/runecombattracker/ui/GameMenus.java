package com.runecombattracker.ui;

import net.runelite.api.Client;
import net.runelite.api.gameval.InterfaceID;

/** Tells whether the game is showing a window that the meter should get out of the way of. */
final class GameMenus
{
	/**
	 * Where large windows open, such as the bank, shops, activity screens and the world map. Each of
	 * the game's screen layouts has its own.
	 */
	private static final int[] WINDOW_SLOTS = {
		// Fixed
		InterfaceID.Toplevel.MAINMODAL, InterfaceID.Toplevel.FLOATER,
		// Resizable, classic
		InterfaceID.ToplevelOsrsStretch.MAINMODAL, InterfaceID.ToplevelOsrsStretch.FLOATER,
		// Resizable, modern
		InterfaceID.ToplevelPreEoc.MAINMODAL, InterfaceID.ToplevelPreEoc.FLOATER,
		// Full screen displays
		InterfaceID.ToplevelDisplay.MAINMODAL, InterfaceID.ToplevelDisplay.DISPLAYMODAL,
		InterfaceID.ToplevelDisplay.FLOATER,
		// Mobile layout
		InterfaceID.ToplevelOsm.MAINMODAL, InterfaceID.ToplevelOsm.FLOATER,
	};

	private GameMenus()
	{
	}

	static boolean isOpen(Client client)
	{
		for (int slot : WINDOW_SLOTS)
		{
			if (client.getComponentTable().get(slot) != null)
			{
				return true;
			}
		}
		return false;
	}
}
