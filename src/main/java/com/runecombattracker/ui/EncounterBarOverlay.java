package com.runecombattracker.ui;

import com.runecombattracker.CombatTrackerConfig;
import com.runecombattracker.tracking.CombatTracker;
import javax.inject.Inject;
import javax.inject.Singleton;
import net.runelite.api.Client;
import net.runelite.client.config.ConfigManager;

/** The Encounter bar on its own, used only while it is detached from the player cells. */
@Singleton
public class EncounterBarOverlay extends AbstractMeterOverlay
{
	@Inject
	private EncounterBarOverlay(Client client, CombatTracker tracker, CombatTrackerConfig config, ConfigManager configManager)
	{
		super(client, tracker, config, configManager, "Encounter bar");
		// Stacks above the player cells while both still sit in the same corner.
		setPriority(PRIORITY_HIGH);
	}

	@Override
	MeterRenderer.Part part(CombatTrackerConfig config)
	{
		return config.detachEncounterBar() && config.showEncounterBar() ? MeterRenderer.Part.ENCOUNTER_BAR : null;
	}
}
