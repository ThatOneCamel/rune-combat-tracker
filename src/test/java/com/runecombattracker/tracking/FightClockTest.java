package com.runecombattracker.tracking;

import org.junit.Test;
import static org.junit.Assert.assertEquals;

public class FightClockTest
{
	private static final double DELTA = 0.001;

	private final CombatTracker tracker = new CombatTracker();
	private final Object boss = new Object();
	private final Object add = new Object();

	private void hit(long time, int amount, Object creature)
	{
		tracker.addHit(new Hit(time, "Me", creature == boss ? "Vorkath" : "Spawn", amount));
		tracker.markAttacked(creature);
	}

	private long shownAt(long now)
	{
		return tracker.current().elapsedMs(now);
	}

	@Test
	public void theClockRunsBetweenHitsWhileDpsHoldsStill()
	{
		hit(10_000, 24, boss);

		assertEquals(0, shownAt(10_000));
		assertEquals(7000, shownAt(17_000));
		assertEquals(10.0, tracker.current().dps, DELTA);

		hit(20_000, 26, boss);
		assertEquals(5.0, tracker.current().dps, DELTA);
		assertEquals(14_000, shownAt(24_000));
		assertEquals(5.0, tracker.current().player.getDps(), DELTA);
	}

	@Test
	public void walkingAwayKeepsTheTimeTheClockReached()
	{
		hit(10_000, 30, boss);

		EncounterStats finished = tracker.expire(25_000, 15_000, held -> false);

		assertEquals(15_000, finished.durationMs);
		assertEquals(15_000, finished.elapsedMs(99_000));
		assertEquals(2.0, finished.dps, DELTA);
		assertEquals(2.0, finished.player.getDps(), DELTA);
	}

	@Test
	public void endingAFightByHandStopsTheClockThen()
	{
		hit(10_000, 30, boss);

		assertEquals(4000, tracker.end(14_000).durationMs);
	}

	@Test
	public void aKillStopsTheClockAndLeavesTheWaitOut()
	{
		hit(10_000, 10, boss);
		hit(40_000, 20, boss);
		tracker.markDied(boss, 40_600);

		assertEquals(30_600, shownAt(50_000));
		EncounterStats finished = tracker.expire(55_000, 15_000, held -> false);

		assertEquals(30_600, finished.durationMs);
		assertEquals(30 / 30.6, finished.dps, DELTA);
	}

	@Test
	public void aDeathReportedBeforeTheKillingBlowStillStopsTheClock()
	{
		hit(10_000, 10, boss);
		tracker.markDied(boss, 20_000);
		hit(20_001, 20, boss);

		assertEquals(10_001, shownAt(30_000));
	}

	@Test
	public void theClockRunsOnWhileAnythingHitIsAlive()
	{
		Object other = new Object();
		hit(10_000, 10, add);
		hit(11_000, 10, other);
		tracker.markDied(add, 12_000);

		assertEquals(20_000, shownAt(30_000));
		tracker.markDied(other, 31_000);
		assertEquals(21_000, shownAt(60_000));
	}

	@Test
	public void hittingSomethingElseAfterAKillStartsTheClockAgain()
	{
		hit(10_000, 10, add);
		tracker.markDied(add, 10_000);
		assertEquals(0, shownAt(18_000));

		hit(20_000, 10, new Object());

		assertEquals(15_000, shownAt(25_000));
	}

	@Test
	public void adsLeftAliveDoNotKeepABossKillRunning()
	{
		hit(10_000, 10, boss);
		tracker.markBoss(boss);
		hit(12_000, 5, add);
		tracker.markDied(boss, 20_000);

		assertEquals(10_000, shownAt(50_000));
		assertEquals(10_000, tracker.expire(35_000, 15_000, held -> false).durationMs);
	}

	@Test
	public void everyBossHitMustDie()
	{
		Object second = new Object();
		hit(10_000, 10, boss);
		tracker.markBoss(boss);
		hit(11_000, 10, second);
		tracker.markBoss(second);
		tracker.markDied(boss, 12_000);

		assertEquals(20_000, shownAt(30_000));
		tracker.markDied(second, 31_000);
		assertEquals(21_000, shownAt(40_000));
	}

	@Test
	public void aBossThatLeavesAliveIsNotAKill()
	{
		hit(10_000, 10, boss);
		tracker.markBoss(boss);
		// Gone from view without dying.
		tracker.forget(boss);

		assertEquals(20_000, shownAt(30_000));
		assertEquals(15_000, tracker.expire(25_000, 15_000, held -> false).durationMs);
	}

	@Test
	public void aKilledBossStaysKilledAfterItDespawns()
	{
		hit(10_000, 10, boss);
		tracker.markBoss(boss);
		tracker.markDied(boss, 16_000);
		tracker.forget(boss);

		assertEquals(6000, tracker.expire(31_000, 15_000, held -> false).durationMs);
	}

	@Test
	public void aBossHitWellAfterItsDeathWasNotFinished()
	{
		hit(10_000, 10, boss);
		tracker.markBoss(boss);
		tracker.markDied(boss, 12_000);

		hit(20_000, 10, boss);

		assertEquals(30_000, shownAt(40_000));
	}

	@Test
	public void theNextFightForgetsTheLastKill()
	{
		hit(10_000, 10, boss);
		tracker.markDied(boss, 11_000);
		tracker.end(26_000);
		hit(30_000, 10, add);

		assertEquals(5000, shownAt(35_000));
	}
}
