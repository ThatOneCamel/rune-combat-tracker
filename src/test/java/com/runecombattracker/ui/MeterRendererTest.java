package com.runecombattracker.ui;

import com.runecombattracker.tracking.CombatTracker;
import com.runecombattracker.tracking.EncounterStats;
import com.runecombattracker.tracking.Hit;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import org.junit.Test;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class MeterRendererTest
{
	private final Graphics2D graphics = new BufferedImage(1200, 600, BufferedImage.TYPE_INT_ARGB).createGraphics();
	private final MeterRenderer renderer = new MeterRenderer();
	private final MeterRenderer.Style style = new MeterRenderer.Style();

	private static EncounterStats fight()
	{
		CombatTracker tracker = new CombatTracker();
		tracker.addHit(new Hit(1000, "Twelve Chars", "Vorkath", 40));
		return tracker.current();
	}

	private MeterRenderer.Frame draw()
	{
		return renderer.draw(graphics, fight(), style);
	}

	@Test
	public void alignmentPlacesTheNarrowerPlayerBar()
	{
		style.alignment = MeterAlignment.LEFT;
		assertEquals(0, draw().playerBar.x);

		style.alignment = MeterAlignment.RIGHT;
		MeterRenderer.Frame right = draw();
		assertEquals(right.size.width, (int) right.playerBar.getMaxX());

		style.alignment = MeterAlignment.CENTER;
		MeterRenderer.Frame centre = draw();
		assertEquals((centre.size.width - centre.playerBar.width) / 2, centre.playerBar.x);
	}

	@Test
	public void detachedPiecesDrawOnlyThemselves()
	{
		style.part = MeterRenderer.Part.ENCOUNTER_BAR;
		MeterRenderer.Frame bar = draw();
		assertTrue(bar.playerBar.isEmpty());
		assertEquals(bar.encounterBar.getSize(), bar.size);

		style.part = MeterRenderer.Part.PLAYER;
		MeterRenderer.Frame player = draw();
		assertTrue(player.encounterBar.isEmpty());
		assertEquals(player.playerBar.getSize(), player.size);
		assertEquals(0, player.playerBar.y);
	}

	@Test
	public void fullEncounterBarKeepsItsNormalWidth()
	{
		MeterRenderer.Frame frame = draw();

		assertEquals(300, frame.encounterBar.width);
		assertTrue(frame.playerBar.width < 300);
	}

	@Test
	public void attachedCompactEncounterBarMatchesThePlayerBar()
	{
		style.compactEncounterBar = true;
		for (boolean compactPlayer : new boolean[]{false, true})
		{
			style.compactPlayers = compactPlayer;
			MeterRenderer.Frame frame = draw();

			assertEquals(frame.playerBar.width, frame.encounterBar.width);
		}
	}

	@Test
	public void attachedCompactEncounterBarAlwaysHasRoomForItsText()
	{
		style.part = MeterRenderer.Part.ENCOUNTER_BAR;
		style.compactEncounterBar = true;
		style.scalePercent = 50;
		int needed = draw().encounterBar.width;

		style.part = MeterRenderer.Part.ALL;
		style.leftStat = CellStat.NONE;
		style.rightStat = CellStat.NONE;

		assertTrue(draw().encounterBar.width >= needed);
	}

	@Test
	public void hidingThePlayerBarLeavesOnlyTheEncounterBar()
	{
		style.showPlayerBars = false;
		MeterRenderer.Frame frame = draw();

		assertTrue(frame.playerBar.isEmpty());
		assertEquals(300, frame.encounterBar.width);
		assertEquals(frame.encounterBar.getSize(), frame.size);
	}

	@Test
	public void compactEncounterBarAloneIsSizedByItsText()
	{
		style.compactEncounterBar = true;
		style.part = MeterRenderer.Part.ENCOUNTER_BAR;
		int detached = draw().encounterBar.width;

		style.part = MeterRenderer.Part.ALL;
		style.showPlayerBars = false;

		assertEquals(detached, draw().size.width);
	}

	@Test
	public void hidingTheEncounterBarLeavesOnlyThePlayerBar()
	{
		style.showEncounterBar = false;
		MeterRenderer.Frame frame = draw();

		assertTrue(frame.encounterBar.isEmpty());
		assertEquals(0, frame.playerBar.y);
		assertEquals(frame.playerBar.getSize(), frame.size);
	}

	@Test
	public void compactEncounterBarShrinksWithoutDps()
	{
		style.part = MeterRenderer.Part.ENCOUNTER_BAR;
		style.compactEncounterBar = true;
		int withDps = draw().encounterBar.width;
		style.showEncounterDps = false;

		assertTrue(draw().encounterBar.width < withDps);
	}

	@Test
	public void compactModesAreSmaller()
	{
		MeterRenderer.Frame full = draw();
		style.compactEncounterBar = true;
		style.compactPlayers = true;
		MeterRenderer.Frame compact = draw();

		assertTrue(compact.encounterBar.width < full.encounterBar.width);
		assertTrue(compact.encounterBar.height < full.encounterBar.height);
		assertTrue(compact.playerBar.height < full.playerBar.height);
	}

	@Test
	public void compactPlayerBarWidensForALongName()
	{
		style.compactPlayers = true;
		style.scalePercent = 50;
		int longName = draw().playerBar.width;
		style.displayName = "YOU";

		assertTrue(draw().playerBar.width < longName);
	}

	@Test
	public void displayNameReplacesTheUsernameUnlessBlank()
	{
		EncounterStats fight = fight();
		assertEquals("Twelve Chars", style.nameOf(fight.player));

		style.displayName = "   ";
		assertEquals("Twelve Chars", style.nameOf(fight.player));

		style.displayName = "  Camel  ";
		assertEquals("Camel", style.nameOf(fight.player));
	}

	@Test
	public void theBarShowsTheDisplayNameWithinItsLimits()
	{
		style.displayName = "A name far\ntoo long to fit";

		assertEquals("A name farto", style.nameOf(fight().player));
	}

	@Test
	public void barHeightAndTextSizeChangeThePlayerBar()
	{
		int normal = draw().playerBar.height;
		style.barHeightPercent = 130;
		assertTrue(draw().playerBar.height > normal);
		style.barHeightPercent = 80;
		assertTrue(draw().playerBar.height < normal);
		// Smaller text lets the rows close up further.
		style.barHeightPercent = 60;
		int atNormalText = draw().playerBar.height;
		style.textSizePercent = 70;
		assertTrue(draw().playerBar.height < atNormalText);
	}

	@Test
	public void emptyCornersRemoveTheStatRow()
	{
		int withStats = draw().playerBar.height;
		style.leftStat = CellStat.NONE;
		int oneCorner = draw().playerBar.height;
		style.rightStat = CellStat.NONE;
		int noCorners = draw().playerBar.height;

		assertEquals(withStats, oneCorner);
		assertTrue(noCorners < oneCorner);
	}

	@Test
	public void everyStatPairFitsInEveryFont()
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
					MeterRenderer.Frame frame = draw();
					assertTrue(frame.playerBar.getMaxX() <= frame.size.width);
					assertTrue(frame.playerBar.getMaxY() <= frame.size.height);
				}
			}
		}
	}

	@Test
	public void bothBarsHaveHoverCardsAndEmptySpaceDoesNot()
	{
		EncounterStats fight = fight();
		MeterRenderer.Frame frame = renderer.draw(graphics, fight, style);
		Rectangle canvas = new Rectangle(0, 0, 1200, 600);

		for (Rectangle hovered : new Rectangle[]{frame.encounterBar, frame.playerBar})
		{
			Point middle = new Point((int) hovered.getCenterX(), (int) hovered.getCenterY());
			assertNotNull(renderer.drawDetails(graphics, fight, frame, middle, canvas));
		}
		assertNull(renderer.drawDetails(graphics, fight, frame, new Point(1, frame.size.height - 2), canvas));
	}

	@Test
	public void theEmptyMeterDrawsAndHoversInEveryMode()
	{
		EncounterStats idle = EncounterStats.idle("Twelve Chars");
		assertTrue(idle.isIdle());
		assertTrue(!fight().isIdle());

		for (boolean compact : new boolean[]{false, true})
		{
			style.compactPlayers = compact;
			style.compactEncounterBar = compact;
			MeterRenderer.Frame frame = renderer.draw(graphics, idle, style);
			for (Rectangle hovered : new Rectangle[]{frame.encounterBar, frame.playerBar})
			{
				Point middle = new Point((int) hovered.getCenterX(), (int) hovered.getCenterY());
				assertNotNull(renderer.drawDetails(graphics, idle, frame, middle, new Rectangle(0, 0, 1200, 600)));
			}
		}
	}

	@Test
	public void statsReadFromThePlayer()
	{
		EncounterStats fight = fight();

		assertEquals("40", CellStat.MAX_HIT.value(fight.player));
		assertEquals("100%", CellStat.ACCURACY.value(fight.player));
		assertEquals("1", CellStat.SWINGS.value(fight.player));
		assertEquals("40", CellStat.DAMAGE.value(fight.player));
	}
}
