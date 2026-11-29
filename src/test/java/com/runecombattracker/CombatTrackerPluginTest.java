package com.runecombattracker;

import com.runecombattracker.debug.CombatDebugPlugin;
import net.runelite.client.RuneLite;
import net.runelite.client.externalplugins.ExternalPluginManager;

/** Launches a developer-mode RuneLite client with this plugin loaded. */
public class CombatTrackerPluginTest
{
	@SuppressWarnings("unchecked")
	public static void main(String[] args) throws Exception
	{
		// The debug log is only available here, and stays off until enabled in the plugin list.
		ExternalPluginManager.loadBuiltin(CombatTrackerPlugin.class, CombatDebugPlugin.class);
		RuneLite.main(args);
	}
}
