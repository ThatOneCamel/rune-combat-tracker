package com.runecombattracker;

import net.runelite.client.RuneLite;
import net.runelite.client.externalplugins.ExternalPluginManager;

/** Launches a developer-mode RuneLite client with this plugin loaded. */
public class CombatTrackerPluginTest
{
	@SuppressWarnings("unchecked")
	public static void main(String[] args) throws Exception
	{
		ExternalPluginManager.loadBuiltin(CombatTrackerPlugin.class);
		RuneLite.main(args);
	}
}
