package com.runecombattracker.tracking;

import com.google.gson.Gson;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.List;
import net.runelite.client.util.Filepath;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class CombatTrackerTest
{
	private static final double DELTA = 0.001;

	@Rule
	public TemporaryFolder folder = new TemporaryFolder();

	private final CombatTracker tracker = new CombatTracker();

	private void hit(long time, String target, int amount)
	{
		tracker.addHit(new Hit(time, "Me", target, amount));
	}

	private void mine(long time, int amount)
	{
		hit(time, "Vorkath", amount);
	}

	@Test
	public void totalsCountZeroesAsSwings()
	{
		mine(1000, 30);
		mine(4000, 0);
		mine(11000, 20);

		EncounterStats e = tracker.current();
		PlayerStats me = e.player;
		assertEquals(10_000, e.durationMs);
		assertEquals(50, me.getDamage());
		assertEquals(3, me.getSwings());
		assertEquals(1, me.getZeroHits());
		assertEquals(30, me.getMaxHit());
		assertEquals(5.0, me.getDps(), DELTA);
		assertEquals(2.0 / 3, me.getAccuracy(), DELTA);
		assertEquals(50.0 / 3, me.getAverageHit(), DELTA);
	}

	@Test
	public void maxRollsAreCountedFromTheGamesMark()
	{
		mine(1000, 48);
		tracker.addHit(new Hit(2000, "Me", "Vorkath", 48, true));
		mine(3000, 0);
		mine(4000, 12);

		PlayerStats me = tracker.current().player;
		// An equal hit without the mark does not count.
		assertEquals(1, me.getMaxRolls());
		assertEquals(0.25, me.getMaxRollRate(), DELTA);
	}

	@Test
	public void aBossHoldsTheFightThroughDowntime()
	{
		Object boss = new Object();
		mine(1000, 10);
		tracker.markBoss(boss);

		for (long now = 1600; now <= 60_000; now += 600)
		{
			assertNull(tracker.expire(now, 15_000, creature -> creature == boss));
		}
		mine(60_500, 10);

		assertEquals(20, tracker.current().totalDamage);
		assertEquals(59_500, tracker.current().durationMs);
	}

	@Test
	public void theTimeoutStartsOnceTheBossIsNoLongerHolding()
	{
		mine(1000, 10);
		tracker.markBoss(new Object());
		// Still held long after the last hit, then the player leaves.
		assertNull(tracker.expire(40_000, 15_000, creature -> true));

		assertNull(tracker.expire(54_999, 15_000, creature -> false));
		EncounterStats finished = tracker.expire(55_000, 15_000, creature -> false);

		assertNotNull(finished);
		// The boss was left alive, so the clock ran until the fight closed.
		assertEquals(54_000, finished.durationMs);
	}

	@Test
	public void aBossThatDespawnsStopsHolding()
	{
		Object boss = new Object();
		mine(1000, 10);
		tracker.markBoss(boss);
		assertNull(tracker.expire(20_000, 15_000, creature -> true));
		tracker.forget(boss);

		assertNotNull(tracker.expire(35_000, 15_000, creature -> true));
	}

	@Test
	public void aBossDoesNotCarryOverToTheNextFight()
	{
		mine(1000, 10);
		tracker.markBoss(new Object());
		tracker.end(2000);
		mine(3000, 10);

		assertNotNull(tracker.expire(18_000, 15_000, creature -> true));
	}

	@Test
	public void openingHitUsesMinimumDuration()
	{
		mine(1000, 24);

		assertEquals(0, tracker.current().durationMs);
		assertEquals(10.0, tracker.current().dps, DELTA);
	}

	@Test
	public void aFightClosedByTheIdleTimeoutRunsUntilItCloses()
	{
		mine(1000, 10);
		mine(7000, 10);

		assertNull(tracker.expire(21_999, 15_000, held -> false));
		EncounterStats finished = tracker.expire(22_000, 15_000, held -> false);

		assertNotNull(finished);
		// Nothing died, so the clock ran to the close: 21s from the first hit.
		assertEquals(21_000, finished.durationMs);
		assertNull(tracker.current());
		assertEquals(22_000, tracker.endedAt());
		assertNull(tracker.end(23_000));
	}

	@Test
	public void nextHitStartsAFreshFight()
	{
		mine(1000, 10);
		tracker.end(2000);
		mine(60_000, 7);

		assertEquals(7, tracker.current().totalDamage);
		assertEquals(2, tracker.encounters().size());
		assertTrue(tracker.encounters().get(0).active);
		assertEquals(10, tracker.encounters().get(1).totalDamage);
	}

	@Test
	public void fightIsNamedAfterTheMostDamagedTarget()
	{
		hit(1000, "Zombified Spawn", 5);
		mine(2000, 40);
		hit(3000, "Zombified Spawn", 5);

		EncounterStats e = tracker.current();
		assertEquals("Vorkath", e.title);
		List<TargetStats> targets = e.player.getTargets();
		assertEquals("Vorkath", targets.get(0).name);
		assertEquals(10, targets.get(1).getDamage());
		assertEquals(2, targets.get(1).getSwings());
	}

	@Test
	public void recentDpsOnlyCoversTheLastMinute()
	{
		mine(0, 600);
		mine(120_000, 60);

		assertEquals(5.5, tracker.current().player.getDps(), DELTA);
		assertEquals(1.0, tracker.current().player.getRecentDps(), DELTA);
	}

	@Test
	public void historyIsCappedAndClearable()
	{
		tracker.setHistoryLimit(2);
		for (int i = 0; i < 4; i++)
		{
			mine(i * 1000L, i + 1);
			tracker.end(i * 1000L);
		}

		assertEquals(2, tracker.encounters().size());
		assertEquals(4, tracker.latest().totalDamage);
		tracker.clear();
		assertNull(tracker.latest());
	}

	@Test
	public void snapshotDoesNotChangeAfterLaterHits()
	{
		mine(1000, 10);
		EncounterStats before = tracker.current();
		mine(2000, 10);

		assertEquals(10, before.totalDamage);
		assertEquals(1, before.player.getSwings());
		assertEquals(20, tracker.current().totalDamage);
	}

	@Test
	public void logAppendsOneLinePerFight() throws Exception
	{
		EncounterLog log = new EncounterLog(Filepath.Unchecked.getRooted(folder.getRoot().toPath()), new Gson());
		mine(1000, 10);
		Filepath file = log.append(tracker.end(2000));
		mine(3000, 12);
		log.append(tracker.end(4000));

		List<String> lines = Files.readAllLines(Filepath.Unchecked.getPath(file), StandardCharsets.UTF_8);
		assertEquals(2, lines.size());
		assertTrue(lines.get(1).contains("\"title\":\"Vorkath\""));
		assertTrue(lines.get(1).contains("\"swings\":1"));
		assertTrue(lines.get(1).contains("\"amount\":12"));
	}
}
