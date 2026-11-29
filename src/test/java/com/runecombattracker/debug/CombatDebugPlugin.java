package com.runecombattracker.debug;

import com.google.gson.Gson;
import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ScheduledExecutorService;
import javax.inject.Inject;
import net.runelite.api.Actor;
import net.runelite.api.ChatMessageType;
import net.runelite.api.Client;
import net.runelite.api.EquipmentInventorySlot;
import net.runelite.api.GameState;
import net.runelite.api.Hitsplat;
import net.runelite.api.Item;
import net.runelite.api.ItemContainer;
import net.runelite.api.NPC;
import net.runelite.api.Player;
import net.runelite.api.Prayer;
import net.runelite.api.Projectile;
import net.runelite.api.Skill;
import net.runelite.api.WidgetNode;
import net.runelite.api.events.ActorDeath;
import net.runelite.api.events.AnimationChanged;
import net.runelite.api.events.ChatMessage;
import net.runelite.api.events.FakeXpDrop;
import net.runelite.api.events.GameTick;
import net.runelite.api.events.HitsplatApplied;
import net.runelite.api.events.MenuOptionClicked;
import net.runelite.api.events.NpcChanged;
import net.runelite.api.events.NpcDespawned;
import net.runelite.api.events.ProjectileMoved;
import net.runelite.api.events.StatChanged;
import net.runelite.api.events.VarbitChanged;
import net.runelite.api.gameval.InventoryID;
import net.runelite.api.gameval.VarPlayerID;
import net.runelite.api.gameval.VarbitID;
import net.runelite.client.RuneLite;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginDescriptor;
import net.runelite.client.util.Text;

/**
 * A developer tool that is not part of the released plugin. While enabled it records the timing of
 * attacks, prayers and hitsplats, to work out how they can be matched, such as when adding
 * weapons to prayer uptime. No player names or chat are recorded. Each time it is enabled it
 * starts a new file.
 */
@PluginDescriptor(
	name = "Combat Tracker Debug Log",
	description = "Developer tool: records combat timing to .runelite/rune-combat-tracker/debug",
	enabledByDefault = false
)
public class CombatDebugPlugin extends Plugin
{
	@Inject
	private Client client;
	@Inject
	private ClientThread clientThread;
	@Inject
	private ScheduledExecutorService executor;
	@Inject
	private Gson gson;

	private final List<Map<String, Object>> pending = new ArrayList<>();
	private final Set<Projectile> seenProjectiles = Collections.newSetFromMap(new IdentityHashMap<>());
	private final Map<Skill, Integer> experience = new LinkedHashMap<>();
	private DebugLogFile file;
	private List<String> lastPrayers = Collections.emptyList();

	public static File directory()
	{
		return new File(new File(RuneLite.RUNELITE_DIR, "rune-combat-tracker"), "debug");
	}

	@Subscribe
	public void onGameTick(GameTick event)
	{
		Player local = client.getLocalPlayer();
		if (local == null || client.getGameState() != GameState.LOGGED_IN)
		{
			return;
		}

		Map<String, Object> line = line("tick");
		lastPrayers = activePrayers();
		line.put("prayers", lastPrayers);
		line.put("prayerPoints", client.getBoostedSkillLevel(Skill.PRAYER));
		line.put("animation", local.getAnimation());
		line.put("target", describe(local.getInteracting()));
		// What the boss checks go on.
		Map<String, Object> healthBar = new LinkedHashMap<>();
		healthBar.put("npcId", client.getVarpValue(VarPlayerID.HPBAR_HUD_NPC));
		healthBar.put("boss", client.getVarbitValue(VarbitID.HPBAR_HUD_BOSS));
		healthBar.put("bossDisabled", client.getVarbitValue(VarbitID.HPBAR_HUD_BOSS_DISABLED));
		healthBar.put("standardDisabled", client.getVarbitValue(VarbitID.HPBAR_HUD_STANDARD_DISABLED));
		line.put("healthBar", healthBar);
		// Which interface is open in which slot, to check what the meter should hide behind.
		List<String> open = new ArrayList<>();
		for (WidgetNode node : client.getComponentTable())
		{
			open.add((node.getHash() >>> 16) + ":" + (node.getHash() & 0xFFFF) + "=" + node.getId());
		}
		Collections.sort(open);
		line.put("interfaces", open);
		Actor target = local.getInteracting();
		if (target != null)
		{
			line.put("targetDead", target.isDead());
			line.put("targetDistance", target.getWorldLocation().distanceTo(local.getWorldLocation()));
		}
		line.put("weaponCategory", client.getVarbitValue(VarbitID.COMBAT_WEAPON_CATEGORY));
		line.put("attackStyle", client.getVarpValue(VarPlayerID.COM_MODE));
		ItemContainer worn = client.getItemContainer(InventoryID.WORN);
		line.put("weapon", item(worn, EquipmentInventorySlot.WEAPON));
		line.put("ammo", item(worn, EquipmentInventorySlot.AMMO));
		line.put("quiver", stack(client.getVarpValue(VarPlayerID.DIZANAS_QUIVER_TEMP_AMMO),
			client.getVarpValue(VarPlayerID.DIZANAS_QUIVER_TEMP_AMMO_AMOUNT)));
		pending.add(line);

		seenProjectiles.removeIf(p -> p.getRemainingCycles() <= 0);
		flush();
	}

	@Subscribe
	public void onNpcChanged(NpcChanged event)
	{
		if (recording())
		{
			Map<String, Object> line = line("npc_changed");
			line.put("npc", describe(event.getNpc()));
			line.put("oldId", event.getOld().getId());
			pending.add(line);
		}
	}

	@Subscribe
	public void onNpcDespawned(NpcDespawned event)
	{
		if (recording())
		{
			Map<String, Object> line = line("npc_despawned");
			line.put("npc", describe(event.getNpc()));
			line.put("dead", event.getNpc().isDead());
			pending.add(line);
		}
	}

	@Subscribe
	public void onActorDeath(ActorDeath event)
	{
		if (recording())
		{
			Map<String, Object> line = line("death");
			line.put("actor", describe(event.getActor()));
			pending.add(line);
		}
	}

	@Subscribe
	public void onVarbitChanged(VarbitChanged event)
	{
		if (!recording())
		{
			return;
		}
		// Catches prayers switched between ticks, as when flicking.
		List<String> prayers = activePrayers();
		if (!prayers.equals(lastPrayers))
		{
			lastPrayers = prayers;
			Map<String, Object> line = line("prayers_changed");
			line.put("prayers", prayers);
			pending.add(line);
		}
	}

	@Subscribe
	public void onMenuOptionClicked(MenuOptionClicked event)
	{
		String option = event.getMenuOption();
		if (recording() && ("Activate".equals(option) || "Deactivate".equals(option)))
		{
			Map<String, Object> line = line("prayer_click");
			line.put("option", option);
			line.put("what", Text.removeTags(event.getMenuTarget()));
			pending.add(line);
		}
	}

	@Subscribe
	public void onAnimationChanged(AnimationChanged event)
	{
		if (!recording())
		{
			return;
		}
		Actor actor = event.getActor();
		Player local = client.getLocalPlayer();
		// Our attacks, our target's, and any thrall's.
		if (local != null && (actor == local || actor == local.getInteracting() || isThrall(actor)))
		{
			Map<String, Object> line = line("animation");
			line.put("actor", describe(actor));
			line.put("animation", actor.getAnimation());
			line.put("prayers", activePrayers());
			pending.add(line);
		}
	}

	@Subscribe
	public void onProjectileMoved(ProjectileMoved event)
	{
		Projectile projectile = event.getProjectile();
		// This fires every frame of a projectile's flight; only its launch is wanted.
		if (!recording() || !seenProjectiles.add(projectile))
		{
			return;
		}
		Map<String, Object> line = line("projectile");
		line.put("id", projectile.getId());
		line.put("from", describe(projectile.getSourceActor()));
		line.put("to", describe(projectile.getTargetActor()));
		line.put("startCycle", projectile.getStartCycle());
		line.put("endCycle", projectile.getEndCycle());
		line.put("prayers", activePrayers());
		pending.add(line);
	}

	@Subscribe
	public void onHitsplatApplied(HitsplatApplied event)
	{
		if (!recording())
		{
			return;
		}
		Hitsplat hitsplat = event.getHitsplat();
		Map<String, Object> line = line("hitsplat");
		line.put("on", describe(event.getActor()));
		line.put("hitsplatType", hitsplat.getHitsplatType());
		line.put("amount", hitsplat.getAmount());
		line.put("mine", hitsplat.isMine());
		line.put("others", hitsplat.isOthers());
		line.put("disappearsCycle", hitsplat.getDisappearsOnGameCycle());
		line.put("prayers", activePrayers());
		pending.add(line);
	}

	@Subscribe
	public void onStatChanged(StatChanged event)
	{
		Skill skill = event.getSkill();
		if (skill != Skill.ATTACK && skill != Skill.STRENGTH && skill != Skill.DEFENCE
			&& skill != Skill.RANGED && skill != Skill.MAGIC && skill != Skill.HITPOINTS)
		{
			return;
		}
		// Remembered even while off, so the first logged gain is a real one.
		Integer before = experience.put(skill, event.getXp());
		if (recording() && before != null && event.getXp() > before)
		{
			addXp(skill, event.getXp() - before);
		}
	}

	@Subscribe
	public void onFakeXpDrop(FakeXpDrop event)
	{
		if (recording())
		{
			addXp(event.getSkill(), event.getXp());
		}
	}

	@Subscribe
	public void onChatMessage(ChatMessage event)
	{
		if (recording() && event.getType() == ChatMessageType.GAMEMESSAGE
			&& Text.removeTags(event.getMessage()).startsWith("You resurrect"))
		{
			pending.add(line("thrall_summoned"));
		}
	}

	@Override
	protected void shutDown()
	{
		clientThread.invoke(this::reset);
	}

	/** Writes out anything not yet saved. Call from the client thread. */
	private void flush()
	{
		if (pending.isEmpty())
		{
			return;
		}
		if (file == null)
		{
			file = new DebugLogFile(directory(), System.currentTimeMillis(), gson);
		}
		List<Map<String, Object>> batch = new ArrayList<>(pending);
		pending.clear();
		DebugLogFile target = file;
		executor.execute(() -> target.append(batch));
	}

	/** Saves what is left and forgets everything tied to this recording. */
	private void reset()
	{
		flush();
		file = null;
		seenProjectiles.clear();
		experience.clear();
	}

	private boolean recording()
	{
		return client.getGameState() == GameState.LOGGED_IN;
	}

	private void addXp(Skill skill, int gained)
	{
		Map<String, Object> line = line("xp");
		line.put("skill", skill.name());
		line.put("gained", gained);
		pending.add(line);
	}

	private Map<String, Object> line(String type)
	{
		Map<String, Object> line = new LinkedHashMap<>();
		line.put("type", type);
		line.put("tick", client.getTickCount());
		line.put("cycle", client.getGameCycle());
		line.put("ms", System.currentTimeMillis());
		return line;
	}

	private List<String> activePrayers()
	{
		List<String> active = new ArrayList<>();
		for (Prayer prayer : Prayer.values())
		{
			if (client.getVarbitValue(prayer.getVarbit()) == 1)
			{
				active.add(prayer.name());
			}
		}
		return active;
	}

	/** Names creatures but never players. */
	private Map<String, Object> describe(Actor actor)
	{
		if (actor == null)
		{
			return null;
		}
		Map<String, Object> description = new LinkedHashMap<>();
		if (actor == client.getLocalPlayer())
		{
			description.put("kind", "self");
		}
		else if (actor instanceof NPC)
		{
			NPC npc = (NPC) actor;
			description.put("kind", "npc");
			description.put("name", npc.getName() == null ? null : Text.removeTags(npc.getName()));
			description.put("id", npc.getId());
			description.put("index", npc.getIndex());
		}
		else
		{
			description.put("kind", "player");
		}
		return description;
	}

	private static boolean isThrall(Actor actor)
	{
		return actor instanceof NPC && actor.getName() != null && actor.getName().toLowerCase().contains("thrall");
	}

	private Map<String, Object> item(ItemContainer worn, EquipmentInventorySlot slot)
	{
		Item item = worn == null ? null : worn.getItem(slot.getSlotIdx());
		return item == null ? null : stack(item.getId(), item.getQuantity());
	}

	private Map<String, Object> stack(int id, int quantity)
	{
		if (id <= 0 || quantity <= 0)
		{
			return null;
		}
		Map<String, Object> stack = new LinkedHashMap<>();
		stack.put("id", id);
		stack.put("name", client.getItemDefinition(id).getName());
		stack.put("quantity", quantity);
		return stack;
	}
}
