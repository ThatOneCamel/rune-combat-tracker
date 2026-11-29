package com.runecombattracker.ui;

import com.runecombattracker.Features;
import com.runecombattracker.tracking.DotStats;
import com.runecombattracker.tracking.EncounterStats;
import com.runecombattracker.tracking.PlayerStats;
import com.runecombattracker.tracking.PrayerUptime;
import com.runecombattracker.tracking.ResourceStats;
import com.runecombattracker.tracking.TargetStats;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.runelite.client.ui.FontManager;

/**
 * Draws the meter: a slim Encounter bar and a row of player
 * cells, each with a damage bar, plus a detail card for whatever is under the mouse. Does not
 * need a running game, so it can be drawn onto any image.
 */
public class MeterRenderer
{
	// Sizes in pixels at 100%.
	private static final int ENCOUNTER_BAR_HEIGHT = 22;
	private static final int NAME_HEIGHT = 18;
	private static final int BAR_HEIGHT = 24;
	private static final int STATS_HEIGHT = 17;
	private static final int COMPACT_ENCOUNTER_BAR_HEIGHT = 17;
	private static final int COMPACT_BAR_HEIGHT = 19;
	private static final int COMPACT_STATS_HEIGHT = 14;
	private static final int GAP = 4;
	private static final int PADDING = 6;
	private static final int ENCOUNTER_BAR_WIDTH = 300;
	private static final int DETAIL_WIDTH = 190;
	private static final int DETAIL_ROW = 16;
	/** The detail card stops shrinking here, to stay readable on a small meter. */
	private static final double MIN_DETAIL_SCALE = 0.8;
	private static final String SELF_ALIAS = "YOU";

	private static final Color TIMER = new Color(0x64B5F6);
	private static final Color TEXT = Color.WHITE;
	private static final Color MUTED = new Color(255, 255, 255, 170);
	private static final Color SHADOW = new Color(0, 0, 0, 200);
	private static final Color DAMAGE_GROUP = new Color(0xFF6E2C);
	private static final Color HIT_GROUP = new Color(0x82B1FF);
	private static final Color TARGET_GROUP = new Color(0x00E676);
	private static final Color DOT_GROUP = new Color(0xB388FF);
	private static final Color RESOURCE_GROUP = new Color(0xFFCA28);
	private static final Color ZERO_SEGMENT = new Color(0x616161);
	private static final Color MAX_SEGMENT = new Color(0xFFCA28);
	private static final Color UNATTRIBUTED_BAR = new Color(0x555555);
	/** Bar colours for other players. */
	private static final Color[] PARTY_BARS = {
		new Color(0x3F51B5), new Color(0x2E7D32), new Color(0xFF9800), new Color(0x7E57C2),
		new Color(0x0097A7), new Color(0x991717), new Color(0x9E9D24), new Color(0x795548),
	};

	private static final String SMOOTH_FAMILY = "Segoe UI";

	/** Which pieces to draw. */
	public enum Part
	{
		ALL, ENCOUNTER_BAR, PLAYERS
	}

	/** How the meter should look. The defaults are those of the plugin's settings. */
	public static final class Style
	{
		public Part part = Part.ALL;
		/** The current time, which an open fight's clock runs to. Zero holds it at the last hit. */
		public long now;
		public MeterLayout layout = MeterLayout.HORIZONTAL;
		public MeterAlignment alignment = MeterAlignment.CENTER;
		public MeterFont font = MeterFont.RUNESCAPE;
		public int scalePercent = 100;
		public int cellWidth = 124;
		public int maxPlayers = 8;
		public int backgroundOpacityPercent = 55;
		public Color selfColor = new Color(0xE91E63);
		public boolean showSelfMarker;
		public Color selfMarkerColor = new Color(0xFC739F);
		public boolean showMaxHitBar = true;
		public Color maxHitBarColor = new Color(0x00E676);
		public boolean showEncounterBar = true;
		public boolean showEncounterTarget = true;
		public boolean showEncounterDps = true;
		public boolean showEncounterRank = true;
		/** Height of the player cells, on top of the overall scale. */
		public int barHeightPercent = 100;
		/** Size of the text in the player cells, on top of the overall scale. */
		public int textSizePercent = 100;
		public boolean compactEncounterBar;
		public boolean showPlayerBars = true;
		public boolean compactPlayers;
		public boolean showSelfAsYou;
		public CellStat leftStat = CellStat.MAX_HIT;
		public CellStat rightStat = CellStat.SWINGS;

		private String fightTime(EncounterStats encounter)
		{
			return Format.duration(encounter.elapsedMs(now));
		}

		private int backgroundAlpha()
		{
			return backgroundOpacityPercent * 255 / 100;
		}

		private String nameOf(PlayerStats player)
		{
			return showSelfAsYou && player.isSelf() ? SELF_ALIAS : player.name;
		}
	}

	/**
	 * Fonts and sizes for one scale. Everything is laid out in whole pixels, because shrinking a
	 * finished drawing blurs its text.
	 */
	private static final class Sizes
	{
		final double scale;
		final boolean pixelFont;
		final Font small;
		final Font smallBold;
		final Font name;
		final Font big;
		final int gap;
		final int padding;

		Sizes(MeterFont font, double scale, int textPercent)
		{
			this.scale = scale;
			pixelFont = font == MeterFont.RUNESCAPE;
			Font smallBase;
			Font smallBoldBase;
			Font nameBase;
			Font bigBase;
			if (pixelFont)
			{
				// A pixel font is only sharp at its own size, so only the boxes scale.
				smallBase = FontManager.getRunescapeSmallFont();
				smallBoldBase = smallBase;
				nameBase = FontManager.getRunescapeBoldFont();
				bigBase = nameBase;
			}
			else
			{
				smallBase = smooth(Font.PLAIN, 11, 10);
				smallBoldBase = smooth(Font.BOLD, 11, 10);
				nameBase = smooth(Font.BOLD, 12, 11);
				bigBase = smooth(Font.BOLD, 16, 13);
			}
			small = resize(smallBase, textPercent);
			smallBold = resize(smallBoldBase, textPercent);
			name = resize(nameBase, textPercent);
			big = resize(bigBase, textPercent);
			gap = Math.max(2, px(GAP));
			padding = Math.max(3, px(PADDING));
		}

		private static Font resize(Font font, int percent)
		{
			// The font is left untouched at 100%, which is where a pixel font is sharpest.
			return percent == 100 ? font : font.deriveFont(font.getSize2D() * percent / 100f);
		}

		private Font smooth(int style, int size, int smallest)
		{
			return new Font(SMOOTH_FAMILY, style, Math.max(smallest, px(size)));
		}

		int px(int atFullSize)
		{
			return (int) Math.round(atFullSize * scale);
		}

		/** A scaled row height that never gets too short for its text. */
		int row(Graphics2D g, int atFullSize, Font font)
		{
			return Math.max(px(atFullSize), capHeight(g, font) + 5);
		}

		/** A row of a player cell, which the user can squeeze a little closer to its text. */
		int cellRow(Graphics2D g, int atFullSize, Font font, int heightPercent)
		{
			return Math.max((int) Math.round(atFullSize * scale * heightPercent / 100), capHeight(g, font) + 4);
		}
	}

	/** The measurements shared by every player cell. */
	private static final class CellShape
	{
		int width;
		/** Zero in compact cells, where the name sits on the bar. */
		int nameHeight;
		int barHeight;
		/** Zero when both corners are empty. */
		int statsHeight;

		int height()
		{
			return nameHeight + barHeight + statsHeight;
		}
	}

	/** Where things were drawn, in screen pixels, for matching the mouse against. */
	public static final class Frame
	{
		public final Dimension size;
		/** Empty if the Encounter bar was not drawn. */
		public final Rectangle encounterBar;
		public final List<Rectangle> cells;
		final List<PlayerStats> shown;
		private final Style style;

		private Frame(Dimension size, Rectangle encounterBar, List<Rectangle> cells, List<PlayerStats> shown, Style style)
		{
			this.style = style;
			this.size = size;
			this.encounterBar = encounterBar;
			this.cells = cells;
			this.shown = shown;
		}
	}

	private static final class Row
	{
		final String label;
		final String value;
		final Color group;
		/** Fractions of a segmented bar, drawn instead of text when set. */
		final double[] segments;

		Row(Color group, String label, String value)
		{
			this.group = group;
			this.label = label;
			this.value = value;
			this.segments = null;
		}

		Row(Color group, double... segments)
		{
			this.group = group;
			this.label = null;
			this.value = null;
			this.segments = segments;
		}

		/** A gap between groups. */
		static Row divider()
		{
			return new Row(null, null, null);
		}
	}

	public Frame draw(Graphics2D graphics, EncounterStats encounter, Style style)
	{
		Sizes sizes = new Sizes(style.font, style.scalePercent / 100.0, 100);
		Sizes cellSizes = new Sizes(style.font, style.scalePercent / 100.0, style.textSizePercent);
		Graphics2D g = prepare(graphics, sizes);
		boolean horizontal = style.layout == MeterLayout.HORIZONTAL;
		boolean withEncounterBar = style.part != Part.PLAYERS && style.showEncounterBar;
		List<PlayerStats> shown = style.part == Part.ENCOUNTER_BAR || !style.showPlayerBars
			? Collections.emptyList()
			: visiblePlayers(encounter, style.maxPlayers);

		CellShape shape = cellShape(g, shown, style, cellSizes);
		if (style.part == Part.ALL && style.showEncounterBar && style.compactEncounterBar)
		{
			shape.width = Math.max(shape.width, compactEncounterBarWidth(g, encounter, style, sizes));
		}
		int count = shown.size();
		int cellsWidth = count == 0 ? 0
			: horizontal ? count * shape.width + (count - 1) * sizes.gap : shape.width;

		int encounterWidth = 0;
		int encounterHeight = 0;
		if (withEncounterBar)
		{
			encounterHeight = sizes.row(g, style.compactEncounterBar ? COMPACT_ENCOUNTER_BAR_HEIGHT : ENCOUNTER_BAR_HEIGHT, sizes.small);
			if (style.compactEncounterBar)
			{
				// Attached, a compact bar is as wide as a player cell. Every cell is the same width.
				encounterWidth = style.part == Part.ALL && count > 0
					? shape.width
					: compactEncounterBarWidth(g, encounter, style, sizes);
			}
			else
			{
				// On its own the full bar keeps one width. Attached, it also covers all the cells.
				encounterWidth = Math.max(cellsWidth,
					horizontal || !style.showPlayerBars ? sizes.px(ENCOUNTER_BAR_WIDTH) : shape.width);
			}
		}

		int width = Math.max(encounterWidth, cellsWidth);
		Rectangle encounterBar = new Rectangle(style.alignment.offset(width, encounterWidth), 0, encounterWidth, encounterHeight);
		if (withEncounterBar)
		{
			if (style.compactEncounterBar)
			{
				drawCompactEncounterBar(g, encounter, encounterBar, style, sizes);
			}
			else
			{
				drawEncounterBar(g, encounter, encounterBar, style, sizes);
			}
		}

		int left = style.alignment.offset(width, cellsWidth);
		int top = withEncounterBar ? encounterHeight + sizes.gap : 0;
		double topDps = shown.stream().mapToDouble(PlayerStats::getDps).max().orElse(0);
		List<Rectangle> cells = new ArrayList<>();
		for (int i = 0; i < count; i++)
		{
			Rectangle cell = new Rectangle(
				horizontal ? left + i * (shape.width + sizes.gap) : left,
				top + (horizontal ? 0 : i * (shape.height() + sizes.gap)),
				shape.width, shape.height());
			cells.add(cell);
			drawCell(g, shown.get(i), cell, shape, topDps, style, cellSizes);
		}

		int bottom = cells.isEmpty() ? encounterHeight : cells.get(count - 1).y + shape.height();
		g.dispose();
		return new Frame(new Dimension(width, bottom), encounterBar, cells, shown, style);
	}

	private static CellShape cellShape(Graphics2D g, List<PlayerStats> shown, Style style, Sizes sizes)
	{
		CellShape shape = new CellShape();
		boolean hasStats = style.leftStat != CellStat.NONE || style.rightStat != CellStat.NONE;
		if (style.compactPlayers)
		{
			shape.barHeight = sizes.cellRow(g, COMPACT_BAR_HEIGHT, sizes.name, style.barHeightPercent);
			shape.statsHeight = hasStats
				? sizes.cellRow(g, COMPACT_STATS_HEIGHT, sizes.small, style.barHeightPercent) : 0;
		}
		else
		{
			shape.nameHeight = sizes.cellRow(g, NAME_HEIGHT, sizes.name, style.barHeightPercent);
			shape.barHeight = sizes.cellRow(g, BAR_HEIGHT, sizes.big, style.barHeightPercent);
			shape.statsHeight = hasStats
				? sizes.cellRow(g, STATS_HEIGHT, sizes.small, style.barHeightPercent) : 0;
		}

		// Never so narrow that the two corners run into each other.
		int narrowest = statWidth(g, style.leftStat, sizes) + statWidth(g, style.rightStat, sizes)
			+ sizes.padding * 3;
		if (style.compactPlayers)
		{
			// The name shares the bar with the DPS, so widen enough to show every name in full.
			int dps = g.getFontMetrics(sizes.big).stringWidth("00.00");
			FontMetrics names = g.getFontMetrics(sizes.name);
			int longest = shown.stream().mapToInt(p -> names.stringWidth(style.nameOf(p))).max().orElse(0);
			narrowest = Math.max(narrowest, dps + longest + sizes.padding * 3);
		}
		shape.width = Math.max(sizes.px(style.cellWidth), narrowest);
		return shape;
	}

	private static int statWidth(Graphics2D g, CellStat stat, Sizes sizes)
	{
		if (stat == CellStat.NONE)
		{
			return 0;
		}
		// The prefix and suffix are about the same length, so either corner fits in this.
		return g.getFontMetrics(sizes.small).stringWidth(stat.prefix + " ")
			+ g.getFontMetrics(sizes.smallBold).stringWidth(stat.widest);
	}

	/**
	 * Draws the detail card for the Encounter bar or cell under the mouse.
	 *
	 * @param mouse in the meter's coordinates
	 * @param canvas the whole drawable area in the meter's coordinates
	 * @return the card's bounds, or null if nothing is hovered
	 */
	public Rectangle drawDetails(Graphics2D graphics, EncounterStats encounter, Frame frame, Point mouse, Rectangle canvas)
	{
		Style style = frame.style;
		Sizes sizes = new Sizes(style.font, Math.max(style.scalePercent / 100.0, MIN_DETAIL_SCALE), 100);
		Rectangle anchor = null;
		List<Row> rows = null;
		if (frame.encounterBar.contains(mouse))
		{
			int cardWidth = sizes.px(DETAIL_WIDTH);
			anchor = new Rectangle(mouse.x - cardWidth / 2, frame.encounterBar.y, cardWidth, frame.encounterBar.height);
			rows = encounterRows(encounter, style);
		}
		else
		{
			for (int i = 0; i < frame.cells.size(); i++)
			{
				if (frame.cells.get(i).contains(mouse))
				{
					anchor = frame.cells.get(i);
					rows = playerRows(encounter, frame.shown.get(i));
					break;
				}
			}
		}
		if (rows == null)
		{
			return null;
		}

		Graphics2D g = prepare(graphics, sizes);
		int rowHeight = sizes.row(g, DETAIL_ROW, sizes.small);
		int dividerHeight = sizes.gap + 1;

		int width = Math.max(sizes.px(DETAIL_WIDTH), anchor.width);
		int height = sizes.padding * 2;
		for (Row row : rows)
		{
			height += row.group == null ? dividerHeight : rowHeight;
		}

		int x = anchor.x + (anchor.width - width) / 2;
		x = clamp(x, canvas.x, canvas.x + canvas.width - width);
		int y = anchor.y + anchor.height + sizes.gap;
		if (y + height > canvas.y + canvas.height)
		{
			// No room underneath, so open upwards.
			y = Math.max(canvas.y, anchor.y - sizes.gap - height);
		}
		Rectangle card = new Rectangle(x, y, width, height);

		g.setColor(new Color(17, 17, 17, 235));
		g.fillRect(card.x, card.y, card.width, card.height);

		int rowY = card.y + sizes.padding;
		int inner = card.x + sizes.padding;
		int innerRight = card.x + card.width - sizes.padding;
		for (Row row : rows)
		{
			if (row.group == null)
			{
				g.setColor(new Color(255, 255, 255, 60));
				g.fillRect(inner, rowY + sizes.gap / 2, innerRight - inner, 1);
				rowY += dividerHeight;
				continue;
			}
			g.setColor(row.group);
			g.fillRect(inner, rowY, 2, rowHeight);
			if (row.segments != null)
			{
				drawSegments(g, row.segments, row.group, inner + 6, rowY + rowHeight / 2 - 3,
					innerRight - inner - 6, 6);
			}
			else
			{
				int baseline = baseline(g, sizes.small, rowY, rowHeight);
				g.setFont(sizes.smallBold);
				int valueWidth = g.getFontMetrics().stringWidth(row.value);
				text(g, row.value, innerRight - valueWidth, baseline, TEXT);
				g.setFont(sizes.small);
				text(g, fit(g, row.label, innerRight - inner - valueWidth - 12), inner + 6, baseline, MUTED);
			}
			rowY += rowHeight;
		}
		g.dispose();
		return card;
	}

	private static void drawEncounterBar(Graphics2D g, EncounterStats encounter, Rectangle r, Style style,
		Sizes sizes)
	{
		g.setColor(new Color(17, 17, 17, style.backgroundAlpha()));
		g.fillRect(r.x, r.y, r.width, r.height);
		int baseline = baseline(g, sizes.small, r.y, r.height);
		int pad = sizes.padding;

		String timer = style.fightTime(encounter);
		g.setFont(sizes.smallBold);
		// A greyed-out time means the fight has ended.
		text(g, timer, r.x + pad, baseline, encounter.active ? TIMER : MUTED);
		int titleX = r.x + pad + g.getFontMetrics().stringWidth(timer) + pad + 2;

		List<String> parts = new ArrayList<>();
		long ranked = encounter.players.stream().filter(p -> !p.isUnattributed()).count();
		int rank = selfRank(encounter);
		if (style.showEncounterRank && rank > 0 && ranked > 1 && r.width >= 200)
		{
			parts.add(rank + "/" + ranked);
		}
		if (style.showEncounterDps)
		{
			parts.add(Format.dps(encounter.dps) + " DPS");
		}
		String info = String.join("  |  ", parts);
		int infoWidth = g.getFontMetrics().stringWidth(info);
		// A narrow bar has no room for everything, and the timer matters most.
		int infoX = r.x + r.width - infoWidth - pad;
		if (!info.isEmpty() && infoX > titleX)
		{
			text(g, info, infoX, baseline, TEXT);
		}
		else
		{
			infoX = r.x + r.width;
		}

		if (!style.showEncounterTarget)
		{
			return;
		}
		g.setFont(sizes.small);
		int room = infoX - titleX - pad;
		String title = encounter.active || encounter.isIdle() ? encounter.title : encounter.title + " (ended)";
		if (g.getFontMetrics().stringWidth(title) > room)
		{
			title = encounter.title;
		}
		text(g, fit(g, title, room), titleX, baseline, encounter.active ? TEXT : MUTED);
	}

	/** Wide enough for typical values, so the bar does not jitter as they change. */
	private static int compactEncounterBarWidth(Graphics2D g, EncounterStats encounter, Style style, Sizes sizes)
	{
		FontMetrics metrics = g.getFontMetrics(sizes.smallBold);
		int timer = Math.max(metrics.stringWidth("00:00"),
			metrics.stringWidth(style.fightTime(encounter)));
		if (!style.showEncounterDps)
		{
			return timer + sizes.padding * 2;
		}
		int dps = Math.max(metrics.stringWidth("000.00 DPS"),
			metrics.stringWidth(Format.dps(encounter.dps) + " DPS"));
		return timer + dps + sizes.padding * 4;
	}

	/** Just the fight time and, optionally, total DPS. */
	private static void drawCompactEncounterBar(Graphics2D g, EncounterStats encounter, Rectangle r, Style style,
		Sizes sizes)
	{
		g.setColor(new Color(17, 17, 17, style.backgroundAlpha()));
		g.fillRect(r.x, r.y, r.width, r.height);
		int baseline = baseline(g, sizes.small, r.y, r.height);
		g.setFont(sizes.smallBold);
		text(g, style.fightTime(encounter), r.x + sizes.padding, baseline,
			encounter.active ? TIMER : MUTED);
		if (style.showEncounterDps)
		{
			String dps = Format.dps(encounter.dps) + " DPS";
			text(g, dps, r.x + r.width - sizes.padding - g.getFontMetrics().stringWidth(dps), baseline, TEXT);
		}
	}

	private static void drawCell(Graphics2D g, PlayerStats player, Rectangle cell, CellShape shape,
		double topDps, Style style, Sizes sizes)
	{
		int barY = cell.y + shape.nameHeight;
		int pad = sizes.padding;

		g.setColor(new Color(17, 17, 17, style.backgroundAlpha() * 2 / 3));
		g.fillRect(cell.x, cell.y, cell.width, shape.nameHeight);
		g.setColor(new Color(17, 17, 17, style.backgroundAlpha()));
		g.fillRect(cell.x, barY, cell.width, shape.barHeight + shape.statsHeight);

		Color bar = barColor(player, style);
		int fill = topDps <= 0 ? 0 : (int) Math.round(cell.width * Math.min(1, player.getDps() / topDps));
		g.setColor(new Color(bar.getRed(), bar.getGreen(), bar.getBlue(), 220));
		g.fillRect(cell.x, barY, fill, shape.barHeight);

		// The max hit line sits on top of the damage bar, as long as the share
		// of swings that were max hits.
		if (style.showMaxHitBar && player.getMaxRolls() > 0)
		{
			int thickness = Math.max(2, sizes.px(2));
			// One max hit in a long fight would otherwise be too short to see.
			int length = Math.max(3, (int) Math.round(cell.width * player.getMaxRollRate()));
			g.setColor(style.maxHitBarColor);
			// Compact cells have nothing above the bar, so there the line runs along its top edge.
			int lineY = shape.nameHeight == 0 ? barY : barY - thickness;
			g.fillRect(cell.x, lineY, length, thickness);
		}

		if (style.showSelfMarker && player.isSelf())
		{
			g.setColor(style.selfMarkerColor);
			g.fillRect(cell.x, cell.y + cell.height - 2, cell.width, 2);
		}

		if (style.compactPlayers)
		{
			drawCompactBar(g, player, cell, shape, style, sizes);
		}
		else
		{
			g.setFont(sizes.name);
			String name = fit(g, style.nameOf(player), cell.width - pad);
			text(g, name, cell.x + (cell.width - g.getFontMetrics().stringWidth(name)) / 2,
				baseline(g, sizes.name, cell.y, shape.nameHeight), TEXT);

			int barBaseline = baseline(g, sizes.big, barY, shape.barHeight);
			g.setFont(sizes.big);
			String dps = Format.dps(player.getDps());
			text(g, dps, cell.x + pad, barBaseline, TEXT);
			int unitX = cell.x + pad + g.getFontMetrics().stringWidth(dps) + 3;
			g.setFont(sizes.small);
			if (unitX + g.getFontMetrics().stringWidth("DPS") <= cell.x + cell.width)
			{
				text(g, "DPS", unitX, barBaseline, MUTED);
			}
		}

		if (shape.statsHeight > 0)
		{
			int baseline = baseline(g, sizes.small, barY + shape.barHeight, shape.statsHeight);
			drawLeftStat(g, style.leftStat, player, cell.x + pad, baseline, sizes);
			drawRightStat(g, style.rightStat, player, cell.x + cell.width - pad, baseline, sizes);
		}
	}

	/** Name on the left and DPS on the right, both on the damage bar. */
	private static void drawCompactBar(Graphics2D g, PlayerStats player, Rectangle cell, CellShape shape,
		Style style, Sizes sizes)
	{
		int baseline = baseline(g, sizes.name, cell.y, shape.barHeight);
		g.setFont(sizes.big);
		String dps = Format.dps(player.getDps());
		int dpsX = cell.x + cell.width - sizes.padding - g.getFontMetrics().stringWidth(dps);
		text(g, dps, dpsX, baseline, TEXT);

		g.setFont(sizes.name);
		int nameX = cell.x + sizes.padding;
		text(g, fit(g, style.nameOf(player), dpsX - nameX - sizes.padding), nameX, baseline, TEXT);
	}

	private static void drawLeftStat(Graphics2D g, CellStat stat, PlayerStats player, int x, int baseline,
		Sizes sizes)
	{
		if (stat == CellStat.NONE)
		{
			return;
		}
		g.setFont(sizes.small);
		text(g, stat.prefix, x, baseline, MUTED);
		int valueX = x + g.getFontMetrics().stringWidth(stat.prefix + " ");
		g.setFont(sizes.smallBold);
		text(g, stat.value(player), valueX, baseline, TEXT);
	}

	private static void drawRightStat(Graphics2D g, CellStat stat, PlayerStats player, int right, int baseline,
		Sizes sizes)
	{
		if (stat == CellStat.NONE)
		{
			return;
		}
		g.setFont(sizes.small);
		String suffix = " " + stat.suffix;
		int suffixX = right - g.getFontMetrics().stringWidth(suffix);
		text(g, suffix, suffixX, baseline, MUTED);
		g.setFont(sizes.smallBold);
		String value = stat.value(player);
		text(g, value, suffixX - g.getFontMetrics().stringWidth(value), baseline, TEXT);
	}

	/**
	 * Damage over time has no owner, so it only goes on a player's card when the local player is
	 * the only one in the encounter.
	 */
	static boolean isSoloWithDot(EncounterStats encounter, PlayerStats player)
	{
		return encounter.dot.total > 0 && encounter.players.size() == 1 && player.isSelf();
	}

	private static List<Row> playerRows(EncounterStats encounter, PlayerStats player)
	{
		List<Row> rows = new ArrayList<>();
		boolean withDot = isSoloWithDot(encounter, player);
		rows.add(new Row(DAMAGE_GROUP, "DPS", Format.dps(player.getDps())));
		if (withDot)
		{
			rows.add(new Row(DOT_GROUP, "DoT DPS", Format.dps(encounter.dot.dps)));
			// Both are divided by the same fight time, so they add up.
			rows.add(new Row(DAMAGE_GROUP, "Combined DPS", Format.dps(player.getDps() + encounter.dot.dps)));
		}
		rows.add(new Row(DAMAGE_GROUP, "Last 60s", Format.dps(player.getRecentDps())));
		rows.add(new Row(DAMAGE_GROUP, "Damage", Format.number(player.getDamage())));
		if (Features.MULTIPLAYER && !player.isUnattributed())
		{
			rows.add(new Row(DAMAGE_GROUP, "Share", Format.percent(player.getShare())));
		}
		rows.add(Row.divider());

		int swings = player.getSwings();
		int landed = swings - player.getZeroHits();
		int maxRolls = player.getMaxRolls();
		rows.add(new Row(HIT_GROUP, "Highest hit", Integer.toString(player.getMaxHit())));
		rows.add(new Row(HIT_GROUP, "Swings", Integer.toString(swings)));
		rows.add(new Row(HIT_GROUP, "Hits / zeroes", landed + " / " + player.getZeroHits()));
		rows.add(new Row(HIT_GROUP, "Accuracy", Format.percent(player.getAccuracy())));
		rows.add(new Row(HIT_GROUP, "Average", Format.decimal(player.getAverageHit())));
		rows.add(new Row(HIT_GROUP, "Max hits rolled",
			maxRolls + " (" + Format.percent(player.getMaxRollRate()) + ")"));
		if (swings > 0)
		{
			rows.add(new Row(HIT_GROUP,
				(double) player.getZeroHits() / swings,
				(double) (landed - maxRolls) / swings,
				player.getMaxRollRate()));
		}
		if (withDot)
		{
			addDotRows(rows, encounter.dot);
		}
		rows.add(Row.divider());

		player.getTargets().stream().limit(4)
			.forEach(t -> rows.add(new Row(TARGET_GROUP, t.name, Format.number(t.getDamage()))));
		return rows;
	}

	/** Adds nothing when there has been no damage over time. */
	private static void addDotRows(List<Row> rows, DotStats dot)
	{
		if (dot.total == 0)
		{
			return;
		}
		rows.add(Row.divider());
		rows.add(new Row(DOT_GROUP, "DoT Damage", Format.number(dot.total)));
		dot.byType.forEach((type, damage) ->
			rows.add(new Row(DOT_GROUP, "  " + type, Format.number(damage))));
	}

	/** Adds nothing when no shield was damaged. */
	private static void addShieldRows(List<Row> rows, int shieldDamage)
	{
		if (shieldDamage > 0)
		{
			rows.add(Row.divider());
			rows.add(new Row(HIT_GROUP, "Shield damage", Format.number(shieldDamage)));
		}
	}

	/** Adds nothing if no recognised attack was made. */
	private static void addUptimeRows(List<Row> rows, PrayerUptime uptime)
	{
		if (uptime.isEmpty())
		{
			return;
		}
		rows.add(Row.divider());
		rows.add(new Row(RESOURCE_GROUP, "Prayer uptime", uptimeText(uptime.total)));
		// With one style the breakdown would only repeat the total.
		if (uptime.byStyle.size() > 1)
		{
			uptime.byStyle.forEach((style, count) ->
				rows.add(new Row(RESOURCE_GROUP, "  " + style, uptimeText(count))));
		}
	}

	private static String uptimeText(PrayerUptime.Count count)
	{
		return Format.percent(count.getRate()) + " (" + count.getPrayed() + "/" + count.getAttacks() + ")";
	}

	/** The local player's spending. Adds nothing if there was none. */
	private static void addResourceRows(List<Row> rows, ResourceStats resources)
	{
		if (resources.isEmpty())
		{
			return;
		}
		rows.add(Row.divider());
		if (resources.prayerLost > 0)
		{
			rows.add(new Row(RESOURCE_GROUP, "Prayer lost", Format.number(resources.prayerLost)));
		}
		if (resources.prayerRestored > 0)
		{
			rows.add(new Row(RESOURCE_GROUP, "Prayer restored", Format.number(resources.prayerRestored)));
		}
		resources.ammo.entrySet().stream().limit(4).forEach(ammo ->
			rows.add(new Row(RESOURCE_GROUP, ammo.getKey(), Format.number(ammo.getValue()))));
	}

	private static List<Row> encounterRows(EncounterStats encounter, Style style)
	{
		List<Row> rows = new ArrayList<>();
		// The bar may hide or trim the target, so the card always names it.
		rows.add(new Row(DAMAGE_GROUP, encounter.title, encounter.active || encounter.isIdle() ? "" : "ended"));
		rows.add(new Row(DAMAGE_GROUP, "Fight time", style.fightTime(encounter)));
		rows.add(new Row(DAMAGE_GROUP, "Total damage", Format.number(encounter.totalDamage)));
		rows.add(new Row(DAMAGE_GROUP, "Total DPS", Format.dps(encounter.dps)));
		PlayerStats best = encounter.player(encounter.maxHitPlayer);
		// Alone, there is no question whose hit it was.
		rows.add(new Row(DAMAGE_GROUP,
			Features.MULTIPLAYER && best != null ? "Top - " + style.nameOf(best) : "Highest hit",
			Integer.toString(encounter.maxHit)));
		addShieldRows(rows, encounter.shieldDamage);
		addDotRows(rows, encounter.dot);
		addUptimeRows(rows, encounter.uptime);
		addResourceRows(rows, encounter.resources);
		rows.add(Row.divider());

		Map<String, Integer> targets = new HashMap<>();
		for (PlayerStats player : encounter.players)
		{
			if (!player.isUnattributed())
			{
				for (TargetStats target : player.getTargets())
				{
					targets.merge(target.name, target.getDamage(), Integer::sum);
				}
			}
		}
		targets.entrySet().stream()
			.sorted(Map.Entry.comparingByValue(Comparator.reverseOrder()))
			.limit(6)
			.forEach(t -> rows.add(new Row(TARGET_GROUP, t.getKey(), Format.number(t.getValue()))));
		return rows;
	}

	/** The top players by damage, always keeping the local player. */
	static List<PlayerStats> visiblePlayers(EncounterStats encounter, int limit)
	{
		List<PlayerStats> all = encounter.players;
		if (all.size() <= limit)
		{
			return all;
		}
		List<PlayerStats> shown = new ArrayList<>(all.subList(0, limit));
		if (shown.stream().noneMatch(PlayerStats::isSelf))
		{
			all.stream().filter(PlayerStats::isSelf).findFirst()
				.ifPresent(self -> shown.set(limit - 1, self));
		}
		return shown;
	}

	private static int selfRank(EncounterStats encounter)
	{
		for (int i = 0; i < encounter.players.size(); i++)
		{
			if (encounter.players.get(i).isSelf())
			{
				return i + 1;
			}
		}
		return 0;
	}

	private static Color barColor(PlayerStats player, Style style)
	{
		if (player.isSelf())
		{
			return style.selfColor;
		}
		return player.isUnattributed()
			? UNATTRIBUTED_BAR
			: PARTY_BARS[Math.floorMod(player.name.hashCode(), PARTY_BARS.length)];
	}

	private static void drawSegments(Graphics2D g, double[] fractions, Color group, int x, int y, int width, int height)
	{
		Color[] colors = {ZERO_SEGMENT, group, MAX_SEGMENT};
		double total = 0;
		int from = x;
		for (int i = 0; i < fractions.length; i++)
		{
			total += fractions[i];
			int to = x + (int) Math.round(width * total);
			if (to > from)
			{
				g.setColor(colors[i % colors.length]);
				g.fillRect(from, y, Math.max(1, to - from - 1), height);
			}
			from = to;
		}
	}

	private static Graphics2D prepare(Graphics2D graphics, Sizes sizes)
	{
		Graphics2D g = (Graphics2D) graphics.create();
		g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, sizes.pixelFont
			? RenderingHints.VALUE_TEXT_ANTIALIAS_OFF
			: RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
		// Whole-pixel glyph positions let the font's hinting keep small text crisp.
		g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_OFF);
		return g;
	}

	/** The height of a capital letter, which is what text should be centred on. */
	private static int capHeight(Graphics2D g, Font font)
	{
		return (int) Math.ceil(font.createGlyphVector(g.getFontRenderContext(), "H").getVisualBounds().getHeight());
	}

	private static int baseline(Graphics2D g, Font font, int top, int height)
	{
		return top + (height + capHeight(g, font) + 1) / 2;
	}

	private static void text(Graphics2D g, String text, int x, int y, Color color)
	{
		g.setColor(SHADOW);
		g.drawString(text, x + 1, y + 1);
		g.setColor(color);
		g.drawString(text, x, y);
	}

	/** Trims text with an ellipsis to fit the width. */
	private static String fit(Graphics2D g, String text, int width)
	{
		FontMetrics metrics = g.getFontMetrics();
		if (metrics.stringWidth(text) <= width)
		{
			return text;
		}
		int length = text.length();
		String ellipsis = g.getFont().canDisplay('…') ? "…" : "..";
		while (length > 0 && metrics.stringWidth(text.substring(0, length) + ellipsis) > width)
		{
			length--;
		}
		return length == 0 ? "" : text.substring(0, length) + ellipsis;
	}

	private static int clamp(int value, int min, int max)
	{
		return Math.max(min, Math.min(max, value));
	}
}
