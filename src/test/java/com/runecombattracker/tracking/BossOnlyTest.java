package com.runecombattracker.tracking;

import java.util.List;
import org.junit.Before;
import org.junit.Test;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

public class BossOnlyTest
{
	private final CombatTracker tracker = new CombatTracker();
	private final Object guard = new Object();
	private final Object boss = new Object();
	private final Object add = new Object();

	@Before
	public void bossesOnly()
	{
		tracker.setBossesOnly(true);
	}

	private void hit(long time, String target, int amount, Object creature)
	{
		tracker.addHit(new Hit(time, "Me", target, amount, HitSource.SELF));
		tracker.markAttacked(creature);
	}

	private EncounterStats hitBoss(long time, int amount)
	{
		hit(time, "Vorkath", amount, boss);
		return tracker.markBoss(boss);
	}

	@Test
	public void otherFightsShowOnTheOverlayButAreNotListed()
	{
		hit(1000, "Guard", 5, guard);
		assertNotNull(tracker.latest());
		assertTrue(tracker.encounters().isEmpty());

		EncounterStats finished = tracker.end(2000);

		assertFalse(finished.boss);
		assertFalse(tracker.isListed(finished));
		assertSame(finished, tracker.latest());
		assertSame(finished, tracker.hidden());
		assertTrue(tracker.encounters().isEmpty());
	}

	@Test
	public void bossFightsAreListedWhileOpenAndAfter()
	{
		assertNull(hitBoss(1000, 10));
		assertEquals(1, tracker.encounters().size());

		EncounterStats finished = tracker.end(2000);

		assertTrue(finished.boss);
		assertSame(finished, tracker.encounters().get(0));
		assertNull(tracker.hidden());
	}

	@Test
	public void aHiddenFightLeavesTheLastBossFightListed()
	{
		hitBoss(1000, 10);
		tracker.end(2000);
		hit(30_000, "Guard", 5, guard);
		tracker.end(31_000);

		assertEquals("Vorkath", tracker.encounters().get(0).title);
		assertEquals(1, tracker.encounters().size());
		assertEquals("Guard", tracker.latest().title);
	}

	@Test
	public void theFirstBossHitStartsAFreshFight()
	{
		hit(1000, "Guard", 5, guard);
		hit(4000, "Guard", 6, guard);
		tracker.addResource(ResourceUse.prayerLost(4000, 3));
		tracker.addResource(ResourceUse.prayerLost(9000, 2));

		EncounterStats split = hitBoss(10_000, 20);

		assertEquals(11, split.totalDamage);
		assertEquals(3000, split.durationMs);
		assertEquals(3, split.resources.prayerLost);
		assertSame(split, tracker.hidden());
		EncounterStats fight = tracker.current();
		assertEquals(20, fight.totalDamage);
		assertEquals(0, fight.durationMs);
		assertEquals(10_000, fight.startTime);
		assertEquals(2, fight.resources.prayerLost);
	}

	@Test
	public void addsHitAfterTheBossStayInItsFight()
	{
		hitBoss(1000, 10);
		hit(3000, "Zombified Spawn", 5, add);
		assertNull(hitBoss(5000, 10));

		assertEquals(25, tracker.current().totalDamage);
	}

	@Test
	public void aBossRecognisedLateIsSplitAtItsFirstHit()
	{
		hit(1000, "Guard", 5, guard);
		hit(4000, "Mystery", 7, boss);
		hit(5000, "Add", 2, add);
		hit(7000, "Mystery", 8, boss);

		EncounterStats split = tracker.markBossesAmongAttacked(creature -> creature == boss);

		assertEquals(5, split.totalDamage);
		assertEquals(17, tracker.current().totalDamage);
		assertEquals(4000, tracker.current().startTime);
		assertTrue(tracker.current().boss);
		// Marking it again on later ticks changes nothing.
		assertNull(tracker.markBossesAmongAttacked(creature -> creature == boss));
		assertEquals(17, tracker.current().totalDamage);
	}

	@Test
	public void creaturesLeftBehindByTheSplitMustBeHitAgain()
	{
		hit(1000, "Guard", 5, guard);
		hitBoss(3000, 10);

		tracker.addDot(new DotHit(4000, "Guard", DotType.POISON, 4), guard, true);
		tracker.addDot(new DotHit(4000, "Vorkath", DotType.VENOM, 6), boss, true);

		assertEquals(6, tracker.current().dot.total);
	}

	@Test
	public void partyHitsOnABossCountAsABossFight()
	{
		hit(1000, "Guard", 5, guard);
		tracker.addHit(new Hit(3000, "Friend", "Vorkath", 9, HitSource.PARTY));

		assertEquals(5, tracker.markBossHit().totalDamage);
		assertEquals(9, tracker.current().totalDamage);
		assertTrue(tracker.current().boss);
		// It does not hold the fight open, as the local player has not hit the boss.
		assertNotNull(tracker.expire(18_000, 15_000, creature -> true));
	}

	@Test
	public void theNextFightIsNotABossFight()
	{
		hitBoss(1000, 10);
		tracker.end(2000);
		hit(3000, "Guard", 5, guard);

		assertFalse(tracker.current().boss);
	}

	@Test
	public void theLastHiddenFightCanBeKeptOnce()
	{
		hit(1000, "Guard", 5, guard);
		EncounterStats hidden = tracker.end(2000);
		hitBoss(30_000, 10);
		tracker.end(31_000);

		assertSame(hidden, tracker.keepHidden());

		List<EncounterStats> listed = tracker.encounters();
		// In the order they happened, newest first.
		assertEquals("Vorkath", listed.get(0).title);
		assertSame(hidden, listed.get(1));
		assertNull(tracker.hidden());
		assertNull(tracker.keepHidden());
	}

	@Test
	public void keepingAnOldFightDropsAnotherWhenTheListIsFull()
	{
		tracker.setHistoryLimit(1);
		hit(1000, "Guard", 5, guard);
		EncounterStats hidden = tracker.end(2000);
		hitBoss(30_000, 10);
		tracker.end(31_000);

		tracker.keepHidden();

		assertEquals(1, tracker.encounters().size());
		assertSame(hidden, tracker.encounters().get(0));
	}

	@Test
	public void clearingForgetsTheHiddenFight()
	{
		hit(1000, "Guard", 5, guard);
		tracker.end(2000);
		tracker.clear();

		assertNull(tracker.hidden());
		assertNull(tracker.latest());
	}

	@Test
	public void everythingIsListedWithTheSettingOff()
	{
		tracker.setBossesOnly(false);
		hit(1000, "Guard", 5, guard);
		assertEquals(1, tracker.encounters().size());
		EncounterStats split = hitBoss(3000, 10);

		assertTrue(tracker.isListed(split));
		assertEquals(2, tracker.encounters().size());
		assertNull(tracker.hidden());
	}
}
