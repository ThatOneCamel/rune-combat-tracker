package com.runecombattracker.tracking;

import org.junit.Test;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class BossListTest
{
	@Test
	public void knowsBossesFromTheHiscoresAndTheExtras()
	{
		for (String boss : new String[]{"Phantom Muspah", "Vorkath", "Obor", "Bryophyta", "Mad Angel", "Zulrah",
			"Dharok the Wretched", "Dusk", "Corrupted Hunllef", "Verzik Vitur", "Tumeken's Warden"})
		{
			assertTrue(boss, BossList.isKnownBoss(boss));
		}
	}

	@Test
	public void ordinaryMonstersAreNotBosses()
	{
		for (String monster : new String[]{"Goblin", "Abyssal demon", "Gargoyle", "Cave kraken", "Unknown", ""})
		{
			assertFalse(monster, BossList.isKnownBoss(monster));
		}
	}

	@Test
	public void namesMatchDespiteCaseSpacingAndALeadingThe()
	{
		assertTrue(BossList.isKnownBoss("phantom muspah"));
		assertTrue(BossList.isKnownBoss("Leviathan"));
		assertTrue(BossList.isKnownBoss("Kree’arra"));
	}

	@Test
	public void eitherTitanNamesTheFightAfterBoth()
	{
		for (String titan : new String[]{"Branda the Fire Queen", "Eldric the Ice King"})
		{
			CombatTracker tracker = new CombatTracker();
			// An add taking more damage does not take the name.
			tracker.addHit(new Hit(1000, "Me", titan, 5, HitSource.SELF));
			tracker.addHit(new Hit(2000, "Me", "Elemental", 50, HitSource.SELF));

			assertEquals("Royal Titans", tracker.current().title);
			assertEquals("Royal Titans", tracker.end(3000).title);
		}
	}

	@Test
	public void bothTitansKeepTheirOwnDamage()
	{
		CombatTracker tracker = new CombatTracker();
		tracker.addHit(new Hit(1000, "Me", "Branda the Fire Queen", 19, HitSource.SELF));
		tracker.addHit(new Hit(2000, "Me", "Eldric the Ice King", 46, HitSource.SELF));

		assertEquals("Royal Titans", tracker.current().title);
		assertEquals("Eldric the Ice King", tracker.current().player("Me").getTargets().get(0).name);
		assertEquals(19, tracker.current().player("Me").getTargets().get(1).getDamage());
	}

	@Test
	public void otherFightsKeepTheirTargetsName()
	{
		CombatTracker tracker = new CombatTracker();
		tracker.addHit(new Hit(1000, "Me", "Vorkath", 5, HitSource.SELF));

		assertEquals("Vorkath", tracker.current().title);
	}

	@Test
	public void usersOwnListIsSplitOnCommasAndLines()
	{
		String list = " Count Draynor, Elvarg\nThe Inadequacy ,";

		assertTrue(BossList.isListed("elvarg", list));
		assertTrue(BossList.isListed("Count Draynor", list));
		assertTrue(BossList.isListed("Inadequacy", list));
		assertFalse(BossList.isListed("Count", list));
		assertFalse(BossList.isListed("", list));
		assertFalse(BossList.isListed("Elvarg", ""));
	}
}
