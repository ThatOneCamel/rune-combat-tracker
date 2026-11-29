package com.runecombattracker.ui;

import com.runecombattracker.CombatTrackerConfig;
import com.runecombattracker.tracking.CombatTracker;
import javax.inject.Inject;
import javax.inject.Singleton;
import net.runelite.api.Client;
import net.runelite.client.config.ConfigManager;

/** The player cells, with the Encounter bar too unless it has been detached. */
@Singleton
public class MeterOverlay extends AbstractMeterOverlay
{
	@Inject
	private MeterOverlay(Client client, CombatTracker tracker, CombatTrackerConfig config, ConfigManager configManager)
	{
		super(client, tracker, config, configManager, "Combat meter");
	}

	@Override
	MeterRenderer.Part part(CombatTrackerConfig config)
	{
		if (config.detachEncounterBar())
		{
			return config.showPlayerBars() ? MeterRenderer.Part.PLAYERS : null;
		}
		return config.showPlayerBars() || config.showEncounterBar() ? MeterRenderer.Part.ALL : null;
	}
}
