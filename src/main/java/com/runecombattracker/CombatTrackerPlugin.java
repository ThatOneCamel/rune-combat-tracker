package com.runecombattracker;

import com.google.gson.Gson;
import com.google.inject.Provides;
import com.runecombattracker.party.RctHitsUpdate;
import com.runecombattracker.tracking.AmmoCounter;
import com.runecombattracker.tracking.AttackStyle;
import com.runecombattracker.tracking.BossList;
import com.runecombattracker.tracking.PrayerCounter;
import com.runecombattracker.tracking.ResourceUse;
import com.runecombattracker.tracking.CombatTracker;
import com.runecombattracker.tracking.DotHit;
import com.runecombattracker.tracking.DotType;
import com.runecombattracker.tracking.EncounterLog;
import com.runecombattracker.tracking.EncounterStats;
import com.runecombattracker.tracking.Hit;
import com.runecombattracker.tracking.HitSource;
import com.runecombattracker.ui.AbstractMeterOverlay;
import com.runecombattracker.ui.EncounterBarOverlay;
import com.runecombattracker.ui.MeterOverlay;
import com.runecombattracker.ui.MeterPanel;
import java.awt.Toolkit;
import java.awt.datatransfer.StringSelection;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ScheduledExecutorService;
import javax.inject.Inject;
import javax.swing.SwingUtilities;
import net.runelite.api.Actor;
import net.runelite.api.Client;
import net.runelite.api.EquipmentInventorySlot;
import net.runelite.api.GameState;
import net.runelite.api.Hitsplat;
import net.runelite.api.HitsplatID;
import net.runelite.api.Item;
import net.runelite.api.ItemContainer;
import net.runelite.api.NPC;
import net.runelite.api.Player;
import net.runelite.api.Prayer;
import net.runelite.api.Skill;
import net.runelite.api.events.ActorDeath;
import net.runelite.api.events.AnimationChanged;
import net.runelite.api.events.GameStateChanged;
import net.runelite.api.events.GameTick;
import net.runelite.api.events.HitsplatApplied;
import net.runelite.api.events.NpcDespawned;
import net.runelite.api.events.PlayerDespawned;
import net.runelite.api.events.StatChanged;
import net.runelite.api.gameval.InventoryID;
import net.runelite.api.gameval.VarPlayerID;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.events.ClientShutdown;
import net.runelite.client.events.ConfigChanged;
import net.runelite.client.input.MouseManager;
import net.runelite.client.party.PartyMember;
import net.runelite.client.party.PartyService;
import net.runelite.client.party.WSClient;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginDescriptor;
import net.runelite.client.ui.ClientToolbar;
import net.runelite.client.ui.NavigationButton;
import net.runelite.client.ui.overlay.OverlayManager;
import net.runelite.client.util.Filepath;
import net.runelite.client.util.Text;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@PluginDescriptor(
	name = "Rune Combat Tracker",
	// Names the plugin's data folder. Use the same name for the Plugin Hub entry.
	internalName = "rune-combat-tracker",
	description = "DPS meter with a compact overlay and detailed side panel",
	tags = {"dps", "damage", "meter", "combat", "log"}
)
public class CombatTrackerPlugin extends Plugin
{
	private static final Logger logger = LoggerFactory.getLogger(CombatTrackerPlugin.class);
	/** Higher than any real hitsplat; anything above it from the network is junk. */
	private static final int MAX_PLAUSIBLE_HIT = 5000;
	private static final int MAX_HITS_PER_MESSAGE = 64;
	/** Further than this from a boss, in tiles, the player has left the fight. */
	private static final int BOSS_LEASH_TILES = 32;

	@Inject
	private Client client;
	@Inject
	private ClientThread clientThread;
	@Inject
	private CombatTrackerConfig config;
	@Inject
	private CombatTracker tracker;
	@Inject
	private OverlayManager overlayManager;
	@Inject
	private MeterOverlay meterOverlay;
	@Inject
	private EncounterBarOverlay encounterBarOverlay;
	@Inject
	private ClientToolbar clientToolbar;
	@Inject
	private MouseManager mouseManager;
	@Inject
	private PartyService partyService;
	@Inject
	private WSClient wsClient;
	@Inject
	private ScheduledExecutorService executor;
	@Inject
	private Gson gson;

	private final List<RctHitsUpdate.Entry> outgoing = new ArrayList<>();
	private final PrayerCounter prayerCounter = new PrayerCounter();
	private final AmmoCounter ammoCounter = new AmmoCounter();
	/** An attack seen this tick, waiting for the tick's prayers. */
	private AttackStyle pendingAttack;
	private EncounterLog encounterLog;
	private MeterPanel panel;
	private NavigationButton navButton;
	private long shownRevision;

	@Provides
	CombatTrackerConfig provideConfig(ConfigManager configManager)
	{
		return configManager.getConfig(CombatTrackerConfig.class);
	}

	@Override
	protected void startUp() throws IOException
	{
		encounterLog = new EncounterLog(getPluginDirectory(), gson);
		tracker.setHistoryLimit(config.historySize());
		tracker.setBossesOnly(config.bossesOnly());
		if (Features.MULTIPLAYER)
		{
			wsClient.registerMessage(RctHitsUpdate.class);
		}
		clientThread.invoke(() ->
		{
			prayerCounter.reset();
			ammoCounter.reset();
			// Switched on mid-session, there may be no prayer change to take a first level from.
			if (client.getGameState() == GameState.LOGGED_IN)
			{
				prayerCounter.update(client.getBoostedSkillLevel(Skill.PRAYER));
			}
		});

		panel = new MeterPanel(new MeterPanel.Actions()
		{
			@Override
			public void endFight()
			{
				CombatTrackerPlugin.this.endFight();
			}

			@Override
			public void keepLastFight()
			{
				saveLog(tracker.keepHidden());
				refreshPanel();
			}

			@Override
			public void clearHistory()
			{
				tracker.clear();
				refreshPanel();
			}

			@Override
			public void copyLogPath()
			{
				copyLogFolder();
			}
		});
		navButton = NavigationButton.builder()
			.tooltip("Rune Combat Tracker")
			.icon(MeterPanel.createIcon())
			.priority(6)
			.panel(panel)
			.build();
		clientToolbar.addNavigation(navButton);

		for (AbstractMeterOverlay overlay : overlays())
		{
			overlay.setEndFight(this::endFight);
			overlayManager.add(overlay);
			// First in line: RuneLite's overlay handler consumes Alt-clicks, and later listeners never see them.
			mouseManager.registerMouseListener(0, overlay.getMouseListener());
		}
		refreshPanel();
	}

	@Override
	protected void shutDown()
	{
		finish(tracker.end(System.currentTimeMillis()));
		for (AbstractMeterOverlay overlay : overlays())
		{
			mouseManager.unregisterMouseListener(overlay.getMouseListener());
			overlayManager.remove(overlay);
		}
		clientToolbar.removeNavigation(navButton);
		MeterPanel closing = panel;
		SwingUtilities.invokeLater(closing::stopClock);
		if (Features.MULTIPLAYER)
		{
			wsClient.unregisterMessage(RctHitsUpdate.class);
		}
		outgoing.clear();
		panel = null;
	}

	@Subscribe
	public void onHitsplatApplied(HitsplatApplied event)
	{
		Player local = client.getLocalPlayer();
		Actor actor = event.getActor();
		Hitsplat hitsplat = event.getHitsplat();
		// A hitsplat on ourselves is damage taken, not dealt.
		if (local == null || local.getName() == null || actor == local)
		{
			return;
		}

		// isMine/isOthers cover direct hits only. Poison, venom and burn are neither.
		if (hitsplat.isMine())
		{
			String target = nameOf(actor);
			boolean maxRoll = isMaxRoll(hitsplat.getHitsplatType());
			tracker.addHit(new Hit(System.currentTimeMillis(), clean(local.getName()), target,
				hitsplat.getAmount(), HitSource.SELF, maxRoll));
			tracker.markAttacked(actor);
			if (actor instanceof NPC && isNamedBoss(target))
			{
				finish(tracker.markBoss(actor));
			}
			if (Features.MULTIPLAYER && config.shareDamage() && partyService.isInParty())
			{
				outgoing.add(new RctHitsUpdate.Entry(target, hitsplat.getAmount(), maxRoll));
			}
		}
		else if (hitsplat.isOthers())
		{
			tracker.markShared(actor);
			if (Features.MULTIPLAYER && config.showOthers() && actor instanceof NPC)
			{
				tracker.addHit(new Hit(System.currentTimeMillis(), CombatTracker.UNATTRIBUTED_NAME, nameOf(actor),
					hitsplat.getAmount(), HitSource.UNATTRIBUTED));
			}
		}
		else if (isShieldDamage(actor, hitsplat.getHitsplatType()))
		{
			tracker.addShieldDamage(hitsplat.getAmount(), actor);
		}
		else
		{
			DotType type = dotType(hitsplat.getHitsplatType());
			if (type != null && config.trackDot())
			{
				tracker.addDot(new DotHit(System.currentTimeMillis(), nameOf(actor), type, hitsplat.getAmount()),
					actor, config.dotUnsharedOnly());
			}
		}
	}

	@Subscribe
	public void onAnimationChanged(AnimationChanged event)
	{
		Actor actor = event.getActor();
		if (actor == client.getLocalPlayer())
		{
			AttackStyle style = AttackStyle.ofAnimation(actor.getAnimation());
			if (style != null)
			{
				pendingAttack = style;
			}
		}
	}

	/**
	 * Prayers are read at the end of the attack's tick, not when the hit lands, by when they may
	 * have been switched.
	 */
	private void countAttack()
	{
		AttackStyle style = pendingAttack;
		pendingAttack = null;
		if (style == null || !Features.PRAYER_UPTIME || !config.trackUptime())
		{
			return;
		}
		boolean prayed = false;
		for (Prayer prayer : style.prayers)
		{
			prayed |= client.getVarbitValue(prayer.getVarbit()) == 1;
		}
		tracker.addResource(ResourceUse.attack(System.currentTimeMillis(), style, prayed));
	}

	@Subscribe
	public void onStatChanged(StatChanged event)
	{
		if (event.getSkill() != Skill.PRAYER)
		{
			return;
		}
		// Always counted, so that the level stays current while tracking is off.
		int change = prayerCounter.update(event.getBoostedLevel());
		if (change != 0 && config.trackPrayer())
		{
			long now = System.currentTimeMillis();
			tracker.addResource(change < 0
				? ResourceUse.prayerLost(now, -change)
				: ResourceUse.prayerRestored(now, change));
		}
	}

	/**
	 * Compared once a tick, because the inventory and equipment update separately and only agree
	 * once both have.
	 */
	private void countAmmo()
	{
		ItemContainer worn = client.getItemContainer(InventoryID.WORN);
		if (client.getGameState() != GameState.LOGGED_IN || worn == null)
		{
			return;
		}
		Map<Integer, Integer> equipped = new HashMap<>();
		Map<Integer, Integer> carried = new HashMap<>();

		Item ammo = worn.getItem(EquipmentInventorySlot.AMMO.getSlotIdx());
		if (ammo != null)
		{
			addStack(equipped, ammo.getId(), ammo.getQuantity());
		}
		// Only thrown weapons stack, so this leaves out bows, blowpipes and charged staves.
		Item weapon = worn.getItem(EquipmentInventorySlot.WEAPON.getSlotIdx());
		if (weapon != null && weapon.getId() > 0 && client.getItemDefinition(weapon.getId()).isStackable())
		{
			addStack(equipped, weapon.getId(), weapon.getQuantity());
		}
		addStack(equipped, client.getVarpValue(VarPlayerID.DIZANAS_QUIVER_TEMP_AMMO),
			client.getVarpValue(VarPlayerID.DIZANAS_QUIVER_TEMP_AMMO_AMOUNT));

		carried.putAll(equipped);
		ItemContainer inventory = client.getItemContainer(InventoryID.INV);
		if (inventory != null)
		{
			for (Item item : inventory.getItems())
			{
				addStack(carried, item.getId(), item.getQuantity());
			}
		}

		long now = System.currentTimeMillis();
		ammoCounter.update(equipped, carried).forEach((id, count) ->
		{
			if (config.trackAmmo())
			{
				tracker.addResource(ResourceUse.ammo(now, clean(client.getItemDefinition(id).getName()), count));
			}
		});
	}

	private static void addStack(Map<Integer, Integer> stacks, int id, int quantity)
	{
		if (id > 0 && quantity > 0)
		{
			stacks.merge(id, quantity, Integer::sum);
		}
	}

	@Subscribe
	public void onActorDeath(ActorDeath event)
	{
		tracker.markDied(event.getActor(), System.currentTimeMillis());
		if (tracker.revision() != shownRevision)
		{
			refreshPanel();
		}
	}

	@Subscribe
	public void onNpcDespawned(NpcDespawned event)
	{
		// Not every monster reports its death before it goes.
		if (event.getNpc().isDead())
		{
			tracker.markDied(event.getNpc(), System.currentTimeMillis());
		}
		tracker.forget(event.getNpc());
	}

	@Subscribe
	public void onPlayerDespawned(PlayerDespawned event)
	{
		tracker.forget(event.getPlayer());
	}

	@Subscribe
	public void onRctHitsUpdate(RctHitsUpdate update)
	{
		// Party messages arrive off the client thread.
		clientThread.invoke(() -> receive(update));
	}

	private void receive(RctHitsUpdate update)
	{
		List<RctHitsUpdate.Entry> entries = update.getHits();
		if (!Features.MULTIPLAYER || !config.showParty() || entries == null || entries.size() > MAX_HITS_PER_MESSAGE)
		{
			return;
		}
		PartyMember me = partyService.getLocalMember();
		PartyMember sender = partyService.getMemberById(update.getMemberId());
		if (sender == null || (me != null && me.getMemberId() == sender.getMemberId()))
		{
			return;
		}
		String name = clean(sender.getDisplayName());
		if (config.nearbyOnly() && !isVisible(name))
		{
			return;
		}
		long now = System.currentTimeMillis();
		for (RctHitsUpdate.Entry entry : entries)
		{
			if (entry != null && entry.getTarget() != null
				&& entry.getAmount() >= 0 && entry.getAmount() <= MAX_PLAUSIBLE_HIT)
			{
				String target = clean(entry.getTarget());
				tracker.addHit(new Hit(now, name, target, entry.getAmount(), HitSource.PARTY,
					entry.isMaxRoll()));
				if (isNamedBoss(target))
				{
					finish(tracker.markBossHit());
				}
			}
		}
	}

	@Subscribe
	public void onGameTick(GameTick event)
	{
		countAmmo();
		countAttack();

		if (!outgoing.isEmpty())
		{
			if (partyService.isInParty())
			{
				partyService.send(new RctHitsUpdate(new ArrayList<>(outgoing)));
			}
			outgoing.clear();
		}

		markHealthBarBoss();
		finish(tracker.expire(System.currentTimeMillis(), config.idleTimeout() * 1000L, this::isHoldingFight));

		if (tracker.revision() != shownRevision)
		{
			refreshPanel();
		}
	}

	@Subscribe
	public void onGameStateChanged(GameStateChanged event)
	{
		// No game ticks arrive on the login screen, so close the fight now.
		if (event.getGameState() == GameState.LOGIN_SCREEN || event.getGameState() == GameState.HOPPING)
		{
			outgoing.clear();
			endFight();
			tracker.forgetAll();
			prayerCounter.reset();
			ammoCounter.reset();
			pendingAttack = null;
		}
	}

	@Subscribe
	public void onConfigChanged(ConfigChanged event)
	{
		if (CombatTrackerConfig.GROUP.equals(event.getGroup()))
		{
			tracker.setHistoryLimit(config.historySize());
			tracker.setBossesOnly(config.bossesOnly());
			refreshPanel();
		}
	}

	@Subscribe
	public void onClientShutdown(ClientShutdown event)
	{
		CompletableFuture<Void> saved = finish(tracker.end(System.currentTimeMillis()));
		if (saved != null)
		{
			event.waitFor(saved);
		}
	}

	private AbstractMeterOverlay[] overlays()
	{
		return new AbstractMeterOverlay[]{meterOverlay, encounterBarOverlay};
	}

	private boolean isNamedBoss(String name)
	{
		return BossList.isKnownBoss(name) || BossList.isListed(name, config.extraBosses());
	}

	/** The game's boss health bar names its monster by id, and may only appear after the first hit. */
	private void markHealthBarBoss()
	{
		int shown = client.getVarpValue(VarPlayerID.HPBAR_HUD_NPC);
		if (shown > 0 && config.useHealthBar())
		{
			finish(tracker.markBossesAmongAttacked(
				creature -> creature instanceof NPC && ((NPC) creature).getId() == shown));
		}
	}

	/**
	 * A boss holds the fight open through pauses, such as phase changes, while it is alive and the
	 * player is still there. One that despawns has already been forgotten by the tracker.
	 */
	private boolean isHoldingFight(Object creature)
	{
		if (!config.holdForBosses())
		{
			return false;
		}
		NPC boss = (NPC) creature;
		Player local = client.getLocalPlayer();
		return local != null && !boss.isDead()
			&& boss.getWorldLocation().distanceTo(local.getWorldLocation()) <= BOSS_LEASH_TILES;
	}

	private void endFight()
	{
		finish(tracker.end(System.currentTimeMillis()));
		refreshPanel();
	}

	/** Saves a just-finished fight, if it is one that gets listed. Accepts null. */
	private CompletableFuture<Void> finish(EncounterStats encounter)
	{
		return encounter != null && tracker.isListed(encounter) ? saveLog(encounter) : null;
	}

	/** Writes a fight to the log if logs are on. Accepts null. */
	private CompletableFuture<Void> saveLog(EncounterStats encounter)
	{
		if (encounter == null || !config.saveLogs())
		{
			return null;
		}
		EncounterLog log = encounterLog;
		return CompletableFuture.runAsync(() ->
		{
			try
			{
				log.append(encounter);
			}
			catch (IOException e)
			{
				logger.warn("Could not save fight log", e);
			}
		}, executor);
	}

	/** Plugins may not open folders, so the path goes on the clipboard to paste into a file browser. */
	private void copyLogFolder()
	{
		Filepath directory = encounterLog.getDirectory();
		Toolkit.getDefaultToolkit().getSystemClipboard()
			.setContents(new StringSelection(directory.toString()), null);
		// So that the path leads somewhere even before the first fight is saved.
		executor.execute(() ->
		{
			try
			{
				directory.createDirectories();
			}
			catch (IOException e)
			{
				logger.warn("Could not create the fight log folder", e);
			}
		});
	}

	/** Safe to call from either the client thread or the Swing thread. */
	private void refreshPanel()
	{
		MeterPanel target = panel;
		if (target != null)
		{
			SwingUtilities.invokeLater(() ->
				target.update(tracker.encounters(), tracker.hidden(), config.bossesOnly()));
			shownRevision = tracker.revision();
		}
	}

	private boolean isVisible(String name)
	{
		String wanted = Text.standardize(name);
		for (Player player : client.getTopLevelWorldView().players())
		{
			if (player != null && player.getName() != null && Text.standardize(player.getName()).equals(wanted))
			{
				return true;
			}
		}
		return false;
	}

	/**
	 * Phantom Muspah's shield is its prayer, so damage to it shows as prayer drain. Other monsters'
	 * prayer drain is left alone.
	 */
	private static boolean isShieldDamage(Actor actor, int hitsplatType)
	{
		return hitsplatType == HitsplatID.PRAYER_DRAIN && actor instanceof NPC
			&& "Phantom Muspah".equals(nameOf(actor));
	}

	/** The kind of damage over time a hitsplat shows, or null for anything else. */
	static DotType dotType(int hitsplatType)
	{
		switch (hitsplatType)
		{
			case HitsplatID.POISON:
				return DotType.POISON;
			case HitsplatID.VENOM:
				return DotType.VENOM;
			case HitsplatID.BURN:
				return DotType.BURN;
			default:
				return null;
		}
	}

	/** The game draws a max hit with its own hitsplat, in each of the damage colours. */
	static boolean isMaxRoll(int hitsplatType)
	{
		switch (hitsplatType)
		{
			case HitsplatID.DAMAGE_MAX_ME:
			case HitsplatID.DAMAGE_MAX_ME_CYAN:
			case HitsplatID.DAMAGE_MAX_ME_ORANGE:
			case HitsplatID.DAMAGE_MAX_ME_YELLOW:
			case HitsplatID.DAMAGE_MAX_ME_WHITE:
			case HitsplatID.DAMAGE_MAX_ME_POISE:
				return true;
			default:
				return false;
		}
	}

	private static String nameOf(Actor actor)
	{
		return actor.getName() == null ? "Unknown" : clean(actor.getName());
	}

	private static String clean(String name)
	{
		return Text.removeTags(name).replace(' ', ' ');
	}
}
