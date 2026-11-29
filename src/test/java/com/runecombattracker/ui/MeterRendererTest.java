package com.runecombattracker.ui;

import com.runecombattracker.tracking.CombatTracker;
import com.runecombattracker.tracking.DotHit;
import com.runecombattracker.tracking.DotType;
import com.runecombattracker.tracking.EncounterStats;
import com.runecombattracker.tracking.Hit;
import com.runecombattracker.tracking.HitSource;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import org.junit.Test;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

public class MeterRendererTest
{
	private final Graphics2D graphics = new BufferedImage(1200, 600, BufferedImage.TYPE_INT_ARGB).createGraphics();
	private final MeterRenderer.Style style = new MeterRenderer.Style();

	private static EncounterStats fight(int players)
	{
		CombatTracker tracker = new CombatTracker();
		for (int i = 0; i < players; i++)
		{
			tracker.addHit(new Hit(1000, "Player " + i, "Vorkath", 40 - i,
				i == 0 ? HitSource.SELF : HitSource.PARTY));
		}
		return tracker.current();
	}

	private MeterRenderer.Frame draw(int players)
	{
		return new MeterRenderer().draw(graphics, fight(players), style);
	}

	@Test
	public void attachedCompactEncounterBarMatchesAPlayerCell()
	{
		style.compactEncounterBar = true;
		for (int players : new int[]{1, 4})
		{
			for (boolean compactPlayers : new boolean[]{false, true})
			{
				style.compactPlayers = compactPlayers;
				MeterRenderer.Frame frame = draw(players);

				assertEquals(frame.cells.get(0).width, frame.encounterBar.width);
			}
		}
	}

	@Test
	public void fullEncounterBarKeepsItsNormalWidthEvenSolo()
	{
		MeterRenderer.Frame solo = draw(1);

		assertEquals(300, solo.encounterBar.width);
		assertTrue(solo.cells.get(0).width < 300);
	}

	@Test
	public void attachedCompactEncounterBarAlwaysHasRoomForItsText()
	{
		style.part = MeterRenderer.Part.ENCOUNTER_BAR;
		style.compactEncounterBar = true;
		style.scalePercent = 50;
		int needed = draw(1).encounterBar.width;

		style.part = MeterRenderer.Part.ALL;
		style.leftStat = CellStat.NONE;
		style.rightStat = CellStat.NONE;

		assertTrue(draw(1).encounterBar.width >= needed);
	}

	@Test
	public void hidingPlayerBarsLeavesOnlyTheEncounterBar()
	{
		style.showPlayerBars = false;
		for (MeterLayout layout : MeterLayout.values())
		{
			style.layout = layout;
			MeterRenderer.Frame frame = draw(4);

			assertTrue(frame.cells.isEmpty());
			assertEquals(300, frame.encounterBar.width);
			assertEquals(frame.encounterBar.getSize(), frame.size);
		}
	}

	@Test
	public void compactEncounterBarAloneIsSizedByItsText()
	{
		style.compactEncounterBar = true;
		style.part = MeterRenderer.Part.ENCOUNTER_BAR;
		int detached = draw(1).encounterBar.width;

		style.part = MeterRenderer.Part.ALL;
		style.showPlayerBars = false;

		assertEquals(detached, draw(1).size.width);
	}

	@Test
	public void hidingTheEncounterBarLeavesOnlyTheCells()
	{
		style.showEncounterBar = false;
		MeterRenderer.Frame frame = draw(1);

		assertTrue(frame.encounterBar.isEmpty());
		assertEquals(0, frame.cells.get(0).y);
		assertEquals(frame.cells.get(0).getSize(), frame.size);
	}

	@Test
	public void compactEncounterBarShrinksWithoutDps()
	{
		// Detached, so the bar is sized by what it shows.
		style.part = MeterRenderer.Part.ENCOUNTER_BAR;
		style.compactEncounterBar = true;
		int withDps = draw(4).encounterBar.width;
		style.showEncounterDps = false;

		assertTrue(draw(4).encounterBar.width < withDps);
	}

	@Test
	public void barHeightAndTextSizeChangeTheCells()
	{
		int normal = draw(1).cells.get(0).height;
		style.barHeightPercent = 130;
		assertTrue(draw(1).cells.get(0).height > normal);
		style.barHeightPercent = 80;
		int shorter = draw(1).cells.get(0).height;
		assertTrue(shorter < normal);
		// Smaller text lets the rows close up further.
		style.barHeightPercent = 60;
		int atNormalText = draw(1).cells.get(0).height;
		style.textSizePercent = 70;
		assertTrue(draw(1).cells.get(0).height < atNormalText);
	}

	@Test
	public void alignmentPlacesNarrowerCellsUnderTheEncounterBar()
	{
		// Two narrow cells still fall short of the full bar.
		style.cellWidth = 110;
		style.alignment = MeterAlignment.LEFT;
		assertEquals(0, draw(2).cells.get(0).x);

		style.alignment = MeterAlignment.RIGHT;
		MeterRenderer.Frame right = draw(2);
		assertEquals(right.size.width, (int) right.cells.get(1).getMaxX());

		style.alignment = MeterAlignment.CENTER;
		MeterRenderer.Frame centre = draw(2);
		int spare = centre.size.width - (int) centre.cells.get(1).getMaxX();
		assertTrue(centre.cells.get(0).x > 0);
		assertTrue(Math.abs(centre.cells.get(0).x - spare) <= 1);
	}

	@Test
	public void alignmentPlacesANarrowerCompactEncounterBarOverTheCells()
	{
		style.compactEncounterBar = true;
		style.alignment = MeterAlignment.RIGHT;
		MeterRenderer.Frame frame = draw(4);

		assertTrue(frame.encounterBar.width < frame.size.width);
		assertEquals(frame.size.width, (int) frame.encounterBar.getMaxX());
		assertEquals(0, frame.cells.get(0).x);
	}

	@Test
	public void detachedPiecesDrawOnlyThemselves()
	{
		style.part = MeterRenderer.Part.ENCOUNTER_BAR;
		MeterRenderer.Frame bar = draw(4);
		assertTrue(bar.cells.isEmpty());
		assertEquals(bar.encounterBar.getSize(), bar.size);

		style.part = MeterRenderer.Part.PLAYERS;
		MeterRenderer.Frame players = draw(1);
		assertTrue(players.encounterBar.isEmpty());
		assertEquals(players.cells.get(0).getSize(), players.size);
		assertEquals(0, players.cells.get(0).y);
	}

	@Test
	public void detachedEncounterBarKeepsItsWidthAsPlayersJoin()
	{
		style.part = MeterRenderer.Part.ENCOUNTER_BAR;

		assertEquals(draw(1).size, draw(6).size);
	}

	@Test
	public void compactModesAreSmaller()
	{
		// Detached, because an attached solo bar takes its width from the cell.
		style.part = MeterRenderer.Part.ENCOUNTER_BAR;
		assertTrue(compactDetachedWidth() < draw(1).encounterBar.width);
		style.part = MeterRenderer.Part.ALL;

		MeterRenderer.Frame full = draw(1);
		style.compactEncounterBar = true;
		style.compactPlayers = true;
		MeterRenderer.Frame compact = draw(1);

		assertTrue(compact.encounterBar.height < full.encounterBar.height);
		assertTrue(compact.cells.get(0).height < full.cells.get(0).height);
	}

	@Test
	public void compactCellsWidenForLongNames()
	{
		style.compactPlayers = true;
		style.scalePercent = 50;
		int longName = draw(1).cells.get(0).width;
		style.showSelfAsYou = true;

		assertTrue(draw(1).cells.get(0).width < longName);
	}

	private int compactDetachedWidth()
	{
		style.compactEncounterBar = true;
		int width = draw(1).encounterBar.width;
		style.compactEncounterBar = false;
		return width;
	}

	@Test
	public void emptyCornersRemoveTheStatRow()
	{
		int withStats = draw(1).cells.get(0).height;
		style.leftStat = CellStat.NONE;
		int oneCorner = draw(1).cells.get(0).height;
		style.rightStat = CellStat.NONE;
		int noCorners = draw(1).cells.get(0).height;

		assertEquals(withStats, oneCorner);
		assertTrue(noCorners < oneCorner);
	}

	@Test
	public void everyStatPairFitsInEveryMode()
	{
		for (MeterFont font : MeterFont.values())
		{
			for (CellStat left : CellStat.values())
			{
				for (CellStat right : CellStat.values())
				{
					style.font = font;
					style.leftStat = left;
					style.rightStat = right;
					style.scalePercent = 50;
					MeterRenderer.Frame frame = draw(3);
					assertTrue(frame.cells.get(2).getMaxX() <= frame.size.width);
					assertTrue(frame.cells.get(2).getMaxY() <= frame.size.height);
				}
			}
		}
	}

	@Test
	public void dotGoesOnAPlayerCardOnlyWhenSolo()
	{
		EncounterStats solo = fightWithDot(1);
		assertTrue(MeterRenderer.isSoloWithDot(solo, solo.player("Player 0")));

		EncounterStats group = fightWithDot(2);
		assertFalse(MeterRenderer.isSoloWithDot(group, group.player("Player 0")));

		EncounterStats noDot = fight(1);
		assertFalse(MeterRenderer.isSoloWithDot(noDot, noDot.player("Player 0")));
	}

	private static EncounterStats fightWithDot(int players)
	{
		CombatTracker tracker = new CombatTracker();
		Object creature = new Object();
		for (int i = 0; i < players; i++)
		{
			tracker.addHit(new Hit(1000, "Player " + i, "Vorkath", 40, i == 0 ? HitSource.SELF : HitSource.PARTY));
		}
		tracker.markAttacked(creature);
		tracker.addDot(new DotHit(2000, "Vorkath", DotType.POISON, 6), creature, true);
		return tracker.current();
	}

	@Test
	public void theEmptyMeterDrawsAndHoversInEveryMode()
	{
		EncounterStats idle = EncounterStats.idle("Chef Camelot");
		assertTrue(idle.isIdle());
		assertFalse(fight(1).isIdle());

		MeterRenderer renderer = new MeterRenderer();
		for (boolean compact : new boolean[]{false, true})
		{
			style.compactPlayers = compact;
			style.compactEncounterBar = compact;
			MeterRenderer.Frame frame = renderer.draw(graphics, idle, style);
			assertEquals(1, frame.cells.size());
			for (Rectangle hovered : new Rectangle[]{frame.encounterBar, frame.cells.get(0)})
			{
				java.awt.Point middle = new java.awt.Point((int) hovered.getCenterX(), (int) hovered.getCenterY());
				assertNotNull(renderer.drawDetails(graphics, idle, frame, middle, new Rectangle(0, 0, 1200, 600)));
			}
		}
	}

	@Test
	public void statsReadFromThePlayer()
	{
		EncounterStats fight = fight(2);

		assertEquals("40", CellStat.MAX_HIT.value(fight.player("Player 0")));
		assertEquals("100%", CellStat.ACCURACY.value(fight.player("Player 0")));
		assertEquals("1", CellStat.SWINGS.value(fight.player("Player 1")));
		assertEquals("39", CellStat.DAMAGE.value(fight.player("Player 1")));
	}
}
