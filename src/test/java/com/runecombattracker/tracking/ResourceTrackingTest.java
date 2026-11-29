package com.runecombattracker.tracking;

import com.google.gson.Gson;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import net.runelite.client.util.Filepath;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class ResourceTrackingTest
{
	private static final double DELTA = 0.001;
	private static final int DARTS = 11230;
	private static final int ARROWS = 11212;

	@Rule
	public TemporaryFolder folder = new TemporaryFolder();

	private final CombatTracker tracker = new CombatTracker();
	private final AmmoCounter ammo = new AmmoCounter();

	private void hit(long time)
	{
		tracker.addHit(new Hit(time, "Me", "Zulrah", 10, HitSource.SELF));
	}

	private static Map<Integer, Integer> stacks(int... idsAndCounts)
	{
		Map<Integer, Integer> stacks = new HashMap<>();
		for (int i = 0; i < idsAndCounts.length; i += 2)
		{
			stacks.put(idsAndCounts[i], idsAndCounts[i + 1]);
		}
		return stacks;
	}

	@Test
	public void shotJustBeforeTheFirstHitCounts()
	{
		tracker.addResource(ResourceUse.ammo(1000, "Dragon arrow", 1));
		tracker.addResource(ResourceUse.ammo(8000, "Dragon arrow", 1));
		assertNull(tracker.current());

		hit(10_000);

		assertEquals(Integer.valueOf(1), tracker.current().resources.ammo.get("Dragon arrow"));
	}

	@Test
	public void spendingAfterTheLastHitDoesNotCount()
	{
		hit(10_000);
		tracker.addResource(ResourceUse.prayerLost(10_300, 1));
		tracker.addResource(ResourceUse.prayerLost(20_000, 9));
		hit(40_000);
		tracker.addResource(ResourceUse.prayerLost(45_000, 5));

		EncounterStats finished = tracker.end(55_000);

		assertEquals(10, finished.resources.prayerLost);
		// The rate is over the whole fight time, which here ran to the close.
		assertEquals(10 * 60.0 / 45, finished.resources.prayerLostPerMinute, DELTA);
	}

	@Test
	public void rateIsLeftOutOfShortFights()
	{
		hit(10_000);
		tracker.addResource(ResourceUse.prayerLost(10_000, 3));
		hit(20_000);

		assertEquals(0, tracker.current().resources.prayerLostPerMinute, DELTA);
	}

	@Test
	public void backToBackFightsDoNotShareSpending()
	{
		hit(10_000);
		tracker.addResource(ResourceUse.prayerLost(10_000, 4));
		tracker.addResource(ResourceUse.ammo(11_000, "Dragon dart", 2));
		tracker.end(10_100);
		hit(12_000);

		assertEquals(0, tracker.current().resources.prayerLost);
		// Spent after the first fight's last hit, so it leads into the second.
		assertEquals(Integer.valueOf(2), tracker.current().resources.ammo.get("Dragon dart"));
	}

	@Test
	public void spendingNeitherStartsNorExtendsAFight()
	{
		tracker.addResource(ResourceUse.prayerLost(1000, 1));
		assertNull(tracker.current());

		hit(2000);
		tracker.addResource(ResourceUse.prayerRestored(9000, 20));

		assertEquals(0, tracker.current().durationMs);
		assertTrue(tracker.expire(17_000, 15_000) != null);
	}

	@Test
	public void prayerCountsChangesNotTheFirstLevel()
	{
		PrayerCounter prayer = new PrayerCounter();

		assertEquals(0, prayer.update(77));
		assertEquals(-3, prayer.update(74));
		assertEquals(20, prayer.update(94));
		prayer.reset();
		assertEquals(0, prayer.update(10));
	}

	@Test
	public void firingUsesAmmoDownToTheLastOne()
	{
		ammo.update(stacks(ARROWS, 2), stacks(ARROWS, 2));

		assertEquals(stacks(ARROWS, 1), ammo.update(stacks(ARROWS, 1), stacks(ARROWS, 1)));
		assertEquals(stacks(ARROWS, 1), ammo.update(stacks(), stacks()));
	}

	@Test
	public void unequippingAndSwappingUseNothing()
	{
		ammo.update(stacks(ARROWS, 3), stacks(ARROWS, 3));

		// Moved to the inventory, then swapped for darts and back.
		assertTrue(ammo.update(stacks(), stacks(ARROWS, 3)).isEmpty());
		assertTrue(ammo.update(stacks(DARTS, 2), stacks(DARTS, 2, ARROWS, 3)).isEmpty());
		assertTrue(ammo.update(stacks(ARROWS, 3), stacks(DARTS, 2, ARROWS, 3)).isEmpty());
	}

	@Test
	public void firingOnTheTickAmmoIsEquippedCounts()
	{
		// Darts equipped, arrows spare. The arrows go on and one is fired within the tick.
		ammo.update(stacks(DARTS, 50), stacks(DARTS, 50, ARROWS, 162));

		assertEquals(stacks(ARROWS, 1), ammo.update(stacks(ARROWS, 161), stacks(DARTS, 50, ARROWS, 161)));
	}

	@Test
	public void addingToTheEquippedStackUsesNothingUnlessSomeIsGone()
	{
		ammo.update(stacks(ARROWS, 10), stacks(ARROWS, 15));

		assertTrue(ammo.update(stacks(ARROWS, 15), stacks(ARROWS, 15)).isEmpty());
	}

	@Test
	public void losingSpareAmmoUsesNothing()
	{
		// Three spare darts leave the inventory, as when dropped or loaded into a blowpipe.
		ammo.update(stacks(DARTS, 100), stacks(DARTS, 103));

		assertTrue(ammo.update(stacks(DARTS, 100), stacks(DARTS, 100)).isEmpty());
	}

	@Test
	public void spareAmmoDoesNotHideAShot()
	{
		ammo.update(stacks(DARTS, 100), stacks(DARTS, 150));

		assertEquals(stacks(DARTS, 1), ammo.update(stacks(DARTS, 99), stacks(DARTS, 149)));
	}

	@Test
	public void aLargeFallIsNotAShot()
	{
		ammo.update(stacks(DARTS, 500), stacks(DARTS, 500));

		assertTrue(ammo.update(stacks(), stacks()).isEmpty());
	}

	@Test
	public void resetForgetsWhatWasCarried()
	{
		ammo.update(stacks(DARTS, 3), stacks(DARTS, 3));
		ammo.reset();

		assertEquals(Collections.emptyMap(), ammo.update(stacks(), stacks()));
	}

	@Test
	public void resourcesAreListedByUseAndLogged() throws Exception
	{
		hit(10_000);
		tracker.addResource(ResourceUse.ammo(10_000, "Dragon arrow", 1));
		tracker.addResource(ResourceUse.ammo(10_000, "Dragon dart", 2));
		tracker.addResource(ResourceUse.prayerLost(10_000, 7));
		EncounterStats finished = tracker.end(11_000);

		assertEquals("Dragon dart", new ArrayList<>(finished.resources.ammo.keySet()).get(0));
		Filepath file = new EncounterLog(Filepath.Unchecked.getRooted(folder.getRoot().toPath()), new Gson()).append(finished);
		String line = Files.readAllLines(Filepath.Unchecked.getPath(file), StandardCharsets.UTF_8).get(0);
		assertTrue(line.contains("\"prayerLost\":7"));
		assertTrue(line.contains("\"Dragon arrow\":1"));
	}
}
