package com.runecombattracker;

import com.runecombattracker.ui.CellStat;
import com.runecombattracker.ui.MeterAlignment;
import com.runecombattracker.ui.MeterFont;
import com.runecombattracker.ui.MeterLayout;
import java.awt.Color;
import net.runelite.client.config.Config;
import net.runelite.client.config.ConfigGroup;
import net.runelite.client.config.ConfigItem;
import net.runelite.client.config.ConfigSection;
import net.runelite.client.config.Range;
import net.runelite.client.config.Units;

@ConfigGroup(CombatTrackerConfig.GROUP)
public interface CombatTrackerConfig extends Config
{
	String GROUP = "runecombattracker";

	@ConfigSection(name = "Fights", description = "When fights end and get saved", position = 0)
	String fightSection = "fights";

	@ConfigSection(name = "Overlay", description = "How the meter looks", position = 1)
	String overlaySection = "overlay";

	@ConfigSection(name = "Encounter bar", description = "The bar with the fight time", position = 2)
	String encounterBarSection = "encounterBar";

	@ConfigSection(name = "Player bars", description = "What each player's bar shows", position = 3)
	String playerSection = "players";

	// No heading while party sharing is held back, as every setting under it is hidden.
	String partySection = "party";

	@Range(min = 3, max = 300)
	@Units(Units.SECONDS)
	@ConfigItem(keyName = "idleTimeout", name = "End fight after", section = fightSection, position = 0,
		description = "A fight ends after this long with no hits from you. "
		+ "While a boss holds the fight open, the time starts once it dies or you leave.")
	default int idleTimeout()
	{
		return 15;
	}

	@Range(min = 1, max = 100)
	@ConfigItem(keyName = "historySize", name = "Fights kept", section = fightSection, position = 4,
		description = "Finished fights kept in the side panel until the client closes")
	default int historySize()
	{
		return 25;
	}

	@ConfigItem(keyName = "saveLogs", name = "Save fight logs", section = fightSection, position = 5,
		description = "Write each finished fight to .runelite/plugin-data/rune-combat-tracker")
	default boolean saveLogs()
	{
		return false;
	}

	@ConfigItem(keyName = "holdForBosses", name = "Keep boss fights open", section = fightSection,
		position = 1,
		description = "Do not end a fight during a boss's downtime while it is alive and you are still there")
	default boolean holdForBosses()
	{
		return true;
	}

	@ConfigItem(keyName = "useHealthBar", name = "Bosses: use health bar", section = fightSection, position = 2,
		description = "Also treat the monster on the game's boss health bar as a boss")
	default boolean useHealthBar()
	{
		return true;
	}

	@ConfigItem(keyName = "extraBosses", name = "Bosses: your own list", section = fightSection, position = 3,
		description = "More monsters to treat as bosses, by name, separated by commas")
	default String extraBosses()
	{
		return "";
	}

	@ConfigItem(keyName = "bossesOnly", name = "Sidebar and logs: bosses only", section = fightSection,
		position = 6, description = "Other fights show on the overlay only. "
		+ "The side panel can still keep the most recent one.")
	default boolean bossesOnly()
	{
		return true;
	}

	@ConfigItem(keyName = "trackDot", name = "Track DoT damage", section = fightSection, position = 7,
		description = "Total poison, venom and burn on targets you have attacked. Kept out of damage and DPS.")
	default boolean trackDot()
	{
		return true;
	}

	@ConfigItem(keyName = "dotUnsharedOnly", name = "DoT: unshared targets only", section = fightSection,
		position = 8, description = "Stop counting DoT on a target once another player is seen hitting it. "
		+ "The game does not say who applied it.")
	default boolean dotUnsharedOnly()
	{
		return true;
	}

	@ConfigItem(keyName = "trackPrayer", name = "Track prayer points", section = fightSection, position = 9,
		description = "Total prayer lost and restored in each fight. Drains by monsters count as lost.")
	default boolean trackPrayer()
	{
		return true;
	}

	@ConfigItem(keyName = "trackAmmo", name = "Track ammunition", section = fightSection, position = 10,
		description = "Count arrows, bolts and thrown weapons used in each fight")
	default boolean trackAmmo()
	{
		return true;
	}

	@ConfigItem(keyName = "trackUptime", name = "Track prayer uptime", section = fightSection, position = 11, hidden = true,
		description = "Experimental. How many attacks had an offensive prayer on. "
		+ "Only crossbows and the Twinflame staff are recognised so far.")
	default boolean trackUptime()
	{
		return true;
	}

	@ConfigItem(keyName = "showOverlay", name = "Show overlay", section = overlaySection, position = 0,
		description = "Show the on-screen meter")
	default boolean showOverlay()
	{
		return true;
	}

	@ConfigItem(keyName = "alwaysShow", name = "Always show overlay", section = overlaySection, position = 1,
		description = "Keep the meter up between fights, and show an empty one before the first")
	default boolean alwaysShow()
	{
		return false;
	}

	@ConfigItem(keyName = "hideInMenus", name = "Hide while menus are open", section = overlaySection,
		position = 2,
		description = "Hide the meter while the bank, shops, activity screens or the world map are open")
	default boolean hideInMenus()
	{
		return true;
	}

	@Range(min = 50, max = 150)
	@Units(Units.PERCENT)
	@ConfigItem(keyName = "scale", name = "Size", section = overlaySection, position = 3,
		description = "Size of the whole meter. You can also Alt-drag its edges.")
	default int scale()
	{
		return 100;
	}

	@ConfigItem(keyName = "font", name = "Font", section = overlaySection, position = 4,
		description = "RuneScape stays sharp at any size. Segoe UI grows and shrinks with the meter.")
	default MeterFont font()
	{
		return MeterFont.RUNESCAPE;
	}

	@ConfigItem(keyName = "layout", name = "Layout", section = overlaySection, position = 5,
		description = "Side by side, or stacked")
	default MeterLayout layout()
	{
		return MeterLayout.HORIZONTAL;
	}

	@ConfigItem(keyName = "alignment", name = "Alignment", section = overlaySection, position = 6,
		description = "How the player bars line up with the Encounter bar while attached. Seen when one is wider than the other.")
	default MeterAlignment alignment()
	{
		return MeterAlignment.CENTER;
	}

	@Range(max = 100)
	@Units(Units.PERCENT)
	@ConfigItem(keyName = "backgroundOpacity", name = "Background opacity", section = overlaySection, position = 7,
		description = "Opacity of the meter's background")
	default int backgroundOpacity()
	{
		return 55;
	}

	@Range(max = 3600)
	@Units(Units.SECONDS)
	@ConfigItem(keyName = "hideAfter", name = "Hide after fight", section = overlaySection, position = 8,
		description = "Hide the meter this long after a fight ends. 0 keeps it up. "
		+ "Ignored while Always show overlay is on.")
	default int hideAfter()
	{
		return 60;
	}

	@ConfigItem(keyName = "showEncounterBar", name = "Show Encounter bar", section = encounterBarSection, position = 0,
		description = "Show the bar with the fight time")
	default boolean showEncounterBar()
	{
		return true;
	}

	@ConfigItem(keyName = "detachEncounterBar", name = "Detach Encounter bar", section = encounterBarSection, position = 1,
		description = "Move and place the Encounter bar separately from the player bars")
	default boolean detachEncounterBar()
	{
		return false;
	}

	@ConfigItem(keyName = "compactEncounterBar", name = "Compact Encounter bar", section = encounterBarSection, position = 2,
		description = "A small bar with the fight time and, if enabled, total DPS")
	default boolean compactEncounterBar()
	{
		return false;
	}

	@ConfigItem(keyName = "showEncounterDps", name = "Show total DPS", section = encounterBarSection, position = 3,
		description = "Show total DPS on the Encounter bar")
	default boolean showEncounterDps()
	{
		return true;
	}

	@ConfigItem(keyName = "showEncounterTarget", name = "Show target name", section = encounterBarSection, position = 4,
		description = "Show the most damaged target. Not shown on a compact bar.")
	default boolean showEncounterTarget()
	{
		return true;
	}

	@ConfigItem(keyName = "showEncounterRank", name = "Show your rank", section = encounterBarSection, position = 5, hidden = true,
		description = "Show your place by damage when there are other players. Needs a wide bar that is not compact.")
	default boolean showEncounterRank()
	{
		return true;
	}

	@ConfigItem(keyName = "showPlayerBars", name = "Show player bars", section = playerSection, position = 0,
		description = "Turn off to show only the Encounter bar")
	default boolean showPlayerBars()
	{
		return true;
	}

	@ConfigItem(keyName = "compactPlayers", name = "Compact player bars", section = playerSection, position = 1,
		description = "Put each name and DPS together on the damage bar")
	default boolean compactPlayers()
	{
		return false;
	}

	@ConfigItem(keyName = "leftStat", name = "Bottom left", section = playerSection, position = 2,
		description = "Shown in the bottom left of each player's bar")
	default CellStat leftStat()
	{
		return CellStat.MAX_HIT;
	}

	@ConfigItem(keyName = "rightStat", name = "Bottom right", section = playerSection, position = 3,
		description = "Shown in the bottom right of each player's bar")
	default CellStat rightStat()
	{
		return CellStat.SWINGS;
	}

	@ConfigItem(keyName = "showSelfAsYou", name = "Show my name as YOU", section = playerSection, position = 4,
		description = "Replaces your name on the overlay. Logs keep your name.")
	default boolean showSelfAsYou()
	{
		return false;
	}

	@Range(min = 110, max = 220)
	@Units(Units.PIXELS)
	@ConfigItem(keyName = "cellWidth", name = "Player width", section = playerSection, position = 5,
		description = "Width of each player's bar at 100% size")
	default int cellWidth()
	{
		return 124;
	}

	@Range(min = 60, max = 160)
	@Units(Units.PERCENT)
	@ConfigItem(keyName = "barHeight", name = "Bar height", section = playerSection, position = 6,
		description = "Height of the player bars. They stop shrinking when the text needs the room.")
	default int barHeight()
	{
		return 100;
	}

	@Range(min = 70, max = 150)
	@Units(Units.PERCENT)
	@ConfigItem(keyName = "textSize", name = "Text size", section = playerSection, position = 7,
		description = "Size of the text on the player bars. The RuneScape font is sharpest at 100%.")
	default int textSize()
	{
		return 100;
	}

	@Range(min = 1, max = 24)
	@ConfigItem(keyName = "maxPlayers", name = "Max players", section = playerSection, position = 8, hidden = true,
		description = "Most players shown. You are always included.")
	default int maxPlayers()
	{
		return 8;
	}

	@ConfigItem(keyName = "selfColor", name = "Your bar colour", section = playerSection, position = 9,
		description = "Colour of your own bar")
	default Color selfColor()
	{
		return new Color(0xE91E63);
	}

	@ConfigItem(keyName = "showSelfMarker", name = "Underline my bar", section = playerSection, position = 10,
		description = "Draw a thin line under your own bar")
	default boolean showSelfMarker()
	{
		return false;
	}

	@ConfigItem(keyName = "selfMarkerColor", name = "Underline colour", section = playerSection, position = 11,
		description = "Colour of the line under your bar")
	default Color selfMarkerColor()
	{
		return new Color(0xFC739F);
	}

	@ConfigItem(keyName = "showMaxHitBar", name = "Max hits rolled line", section = playerSection, position = 12,
		description = "A thin line above each damage bar, showing the share of swings the game marked as max hits")
	default boolean showMaxHitBar()
	{
		return true;
	}

	@ConfigItem(keyName = "maxHitBarColor", name = "Rolled line colour", section = playerSection, position = 13,
		description = "Colour of the max hits rolled line")
	default Color maxHitBarColor()
	{
		return new Color(0x00E676);
	}

	@ConfigItem(keyName = "shareDamage", name = "Share my damage", section = partySection, position = 0, hidden = true,
		description = "Send your hits to your RuneLite party so their meters can show you")
	default boolean shareDamage()
	{
		return true;
	}

	@ConfigItem(keyName = "showParty", name = "Show party members", section = partySection, position = 1, hidden = true,
		description = "Show party members who also run this plugin")
	default boolean showParty()
	{
		return true;
	}

	@ConfigItem(keyName = "nearbyOnly", name = "Nearby members only", section = partySection, position = 2, hidden = true,
		description = "Ignore party members you cannot see, so their fights elsewhere do not mix into yours")
	default boolean nearbyOnly()
	{
		return true;
	}

	@ConfigItem(keyName = "showOthers", name = "Show 'Others' total", section = playerSection, position = 14, hidden = true,
		description = "Lump together damage by other players on your targets. "
			+ "The game does not say who dealt it.")
	default boolean showOthers()
	{
		return false;
	}
}
