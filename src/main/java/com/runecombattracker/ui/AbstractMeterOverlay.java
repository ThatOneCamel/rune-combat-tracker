package com.runecombattracker.ui;

import com.runecombattracker.CombatTrackerConfig;
import com.runecombattracker.tracking.CombatTracker;
import com.runecombattracker.tracking.EncounterStats;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.event.MouseEvent;
import net.runelite.api.Client;
import net.runelite.api.MenuAction;
import net.runelite.api.Player;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.input.MouseAdapter;
import net.runelite.client.input.MouseListener;
import net.runelite.client.ui.overlay.Overlay;
import net.runelite.client.ui.overlay.OverlayLayer;
import net.runelite.client.ui.overlay.OverlayPosition;
import net.runelite.client.util.Text;

/** A movable, resizable piece of the meter with hover details. */
public abstract class AbstractMeterOverlay extends Overlay
{
	private final Client client;
	private final CombatTracker tracker;
	private final CombatTrackerConfig config;
	private final ConfigManager configManager;
	private final MeterRenderer renderer = new MeterRenderer();
	private final ResizeDrag resizeDrag = new ResizeDrag();
	private final MouseListener mouseListener = new MouseAdapter()
	{
		@Override
		public MouseEvent mousePressed(MouseEvent event)
		{
			resizeDrag.press();
			return event;
		}

		@Override
		public MouseEvent mouseReleased(MouseEvent event)
		{
			int scale = resizeDrag.release();
			if (scale != 0)
			{
				saveScale(scale);
			}
			return event;
		}
	};
	/** The size and scale of the last frame, which a resize drag starts from. */
	private Dimension lastSize;
	private int lastScale = 100;
	private Runnable endFight = () -> { };
	/** The empty meter shown when always showing and there is no fight. */
	private EncounterStats idle;

	AbstractMeterOverlay(Client client, CombatTracker tracker, CombatTrackerConfig config,
		ConfigManager configManager, String menuTarget)
	{
		this.client = client;
		this.tracker = tracker;
		this.config = config;
		this.configManager = configManager;
		setPosition(OverlayPosition.TOP_LEFT);
		// Above the game's interfaces so the hover card is not hidden behind them.
		setLayer(OverlayLayer.ABOVE_WIDGETS);
		setResizable(true);
		setMinimumSize(10);
		addMenuEntry(MenuAction.RUNELITE_OVERLAY, "End fight", menuTarget, entry -> endFight.run());
	}

	/** What this overlay draws under the current settings, or null for nothing. */
	abstract MeterRenderer.Part part(CombatTrackerConfig config);

	public void setEndFight(Runnable endFight)
	{
		this.endFight = endFight;
	}

	/** Must be registered first with the mouse manager for resizing to work. */
	public MouseListener getMouseListener()
	{
		return mouseListener;
	}

	private void saveScale(int scale)
	{
		configManager.setConfiguration(CombatTrackerConfig.GROUP, "scale", scale);
	}

	@Override
	public Dimension render(Graphics2D graphics)
	{
		MeterRenderer.Part part = part(config);
		if (part == null || !config.showOverlay() || config.hideInMenus() && GameMenus.isOpen(client))
		{
			return null;
		}
		EncounterStats encounter = encounterToShow();
		if (encounter == null)
		{
			return null;
		}

		// RuneLite asks for a new size through the preferred size. Take it as a scale, then clear
		// it so it does not linger once the player count changes the meter's shape.
		Dimension wanted = getPreferredSize();
		if (wanted != null)
		{
			resizeDrag.resize(wanted, lastSize, lastScale);
			setPreferredSize(null);
		}
		int scale = resizeDrag.scaleOr(config.scale());

		MeterRenderer.Frame frame = renderer.draw(graphics, encounter, style(part, scale));
		lastSize = frame.size;
		lastScale = scale;
		drawHover(graphics, encounter, frame);
		return frame.size;
	}

	private MeterRenderer.Style style(MeterRenderer.Part part, int scale)
	{
		MeterRenderer.Style style = new MeterRenderer.Style();
		style.part = part;
		style.now = System.currentTimeMillis();
		style.scalePercent = scale;
		style.layout = config.layout();
		style.alignment = config.alignment();
		style.font = config.font();
		style.cellWidth = config.cellWidth();
		style.maxPlayers = config.maxPlayers();
		style.backgroundOpacityPercent = config.backgroundOpacity();
		style.selfColor = config.selfColor();
		style.showSelfMarker = config.showSelfMarker();
		style.selfMarkerColor = config.selfMarkerColor();
		style.showMaxHitBar = config.showMaxHitBar();
		style.maxHitBarColor = config.maxHitBarColor();
		style.compactEncounterBar = config.compactEncounterBar();
		style.showEncounterBar = config.showEncounterBar();
		style.showEncounterTarget = config.showEncounterTarget();
		style.showEncounterDps = config.showEncounterDps();
		style.showEncounterRank = config.showEncounterRank();
		style.barHeightPercent = config.barHeight();
		style.textSizePercent = config.textSize();
		style.showPlayerBars = config.showPlayerBars();
		style.compactPlayers = config.compactPlayers();
		style.showSelfAsYou = config.showSelfAsYou();
		style.leftStat = config.leftStat();
		style.rightStat = config.rightStat();
		return style;
	}

	private void drawHover(Graphics2D graphics, EncounterStats encounter, MeterRenderer.Frame frame)
	{
		net.runelite.api.Point mouse = client.getMouseCanvasPosition();
		if (client.isMenuOpen() || mouse.getX() < 0 || mouse.getY() < 0)
		{
			return;
		}
		// The graphics are translated to the overlay, so shift canvas coordinates to match.
		Rectangle bounds = getBounds();
		java.awt.Point local = new java.awt.Point(mouse.getX() - bounds.x, mouse.getY() - bounds.y);
		Rectangle canvas = new Rectangle(-bounds.x, -bounds.y, client.getCanvasWidth(), client.getCanvasHeight());
		renderer.drawDetails(graphics, encounter, frame, local, canvas);
	}

	private EncounterStats encounterToShow()
	{
		EncounterStats latest = tracker.latest();
		if (config.alwaysShow())
		{
			return latest != null ? latest : idle();
		}
		return latest == null || isStale(latest) ? null : latest;
	}

	/** Null until the player's name is known. */
	private EncounterStats idle()
	{
		Player local = client.getLocalPlayer();
		if (local == null || local.getName() == null)
		{
			return null;
		}
		String name = Text.removeTags(local.getName()).replace('\u00A0', ' ');
		if (idle == null || !idle.players.get(0).name.equals(name))
		{
			idle = EncounterStats.idle(name);
		}
		return idle;
	}

	private boolean isStale(EncounterStats encounter)
	{
		return !encounter.active && config.hideAfter() > 0
			&& System.currentTimeMillis() - tracker.endedAt() > config.hideAfter() * 1000L;
	}
}
