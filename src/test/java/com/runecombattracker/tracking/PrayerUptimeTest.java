package com.runecombattracker.tracking;

import com.google.gson.Gson;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import net.runelite.api.Prayer;
import net.runelite.client.util.Filepath;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class PrayerUptimeTest
{
	private static final double DELTA = 0.001;

	@Rule
	public TemporaryFolder folder = new TemporaryFolder();

	private final CombatTracker tracker = new CombatTracker();

	private void hit(long time)
	{
		tracker.addHit(new Hit(time, "Me", "Phantom Muspah", 10, HitSource.SELF));
	}

	private void attack(long time, AttackStyle style, boolean prayed)
	{
		tracker.addResource(ResourceUse.attack(time, style, prayed));
	}

	@Test
	public void recognisesOnlyKnownAttackAnimations()
	{
		assertEquals(AttackStyle.RANGED, AttackStyle.ofAnimation(7552));
		assertEquals(AttackStyle.MAGIC, AttackStyle.ofAnimation(11430));
		// Idle, and a block animation seen in the same fights.
		assertNull(AttackStyle.ofAnimation(-1));
		assertNull(AttackStyle.ofAnimation(424));
	}

	@Test
	public void eachStyleHasItsOwnPrayers()
	{
		assertTrue(AttackStyle.RANGED.prayers.contains(Prayer.RIGOUR));
		assertTrue(AttackStyle.RANGED.prayers.contains(Prayer.DEADEYE));
		assertFalse(AttackStyle.RANGED.prayers.contains(Prayer.MYSTIC_MIGHT));
		assertTrue(AttackStyle.MAGIC.prayers.contains(Prayer.AUGURY));
		assertFalse(AttackStyle.MAGIC.prayers.contains(Prayer.PROTECT_FROM_MAGIC));
	}

	@Test
	public void countsPrayedAttacksByStyleAndInTotal()
	{
		attack(8000, AttackStyle.RANGED, true);
		hit(10_000);
		attack(13_000, AttackStyle.RANGED, false);
		attack(16_000, AttackStyle.RANGED, true);
		attack(19_000, AttackStyle.MAGIC, true);
		hit(22_000);

		PrayerUptime uptime = tracker.current().uptime;
		assertEquals(4, uptime.total.getAttacks());
		assertEquals(3, uptime.total.getPrayed());
		assertEquals(0.75, uptime.total.getRate(), DELTA);
		assertEquals(2, uptime.byStyle.get(AttackStyle.RANGED).getPrayed());
		assertEquals(3, uptime.byStyle.get(AttackStyle.RANGED).getAttacks());
		assertEquals(1.0, uptime.byStyle.get(AttackStyle.MAGIC).getRate(), DELTA);
	}

	@Test
	public void attacksOutsideTheFightAreLeftOut()
	{
		attack(1000, AttackStyle.RANGED, false);
		hit(10_000);
		attack(14_000, AttackStyle.RANGED, false);

		assertTrue(tracker.current().uptime.isEmpty());
	}

	@Test
	public void attacksAreNotSpendingAndAreLogged() throws Exception
	{
		hit(10_000);
		attack(10_000, AttackStyle.MAGIC, false);
		EncounterStats finished = tracker.end(11_000);

		assertTrue(finished.resources.isEmpty());
		Filepath file = new EncounterLog(Filepath.Unchecked.getRooted(folder.getRoot().toPath()), new Gson()).append(finished);
		String line = Files.readAllLines(Filepath.Unchecked.getPath(file), StandardCharsets.UTF_8).get(0);
		assertTrue(line.contains("\"prayerUptime\":{\"MAGIC\":{\"prayed\":0,\"attacks\":1}}"));
	}
}
