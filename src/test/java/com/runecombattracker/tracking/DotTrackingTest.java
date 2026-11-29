package com.runecombattracker.tracking;

import com.google.gson.Gson;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import net.runelite.client.util.Filepath;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class DotTrackingTest
{
	private static final double DELTA = 0.001;

	@Rule
	public TemporaryFolder folder = new TemporaryFolder();

	private final CombatTracker tracker = new CombatTracker();
	// Two creatures that share a name.
	private final Object guard = new Object();
	private final Object otherGuard = new Object();

	private void attack(long time, Object creature)
	{
		tracker.addHit(new Hit(time, "Me", "Guard", 10, HitSource.SELF));
		tracker.markAttacked(creature);
	}

	private void dot(long time, DotType type, int amount, Object creature)
	{
		tracker.addDot(new DotHit(time, "Guard", type, amount), creature, true);
	}

	private int dotTotal()
	{
		return tracker.current().dot.total;
	}

	@Test
	public void dotStaysOutOfEveryOtherTotal()
	{
		attack(0, guard);
		attack(10_000, guard);
		dot(5000, DotType.VENOM, 30, guard);
		dot(8000, DotType.BURN, 2, guard);
		dot(9000, DotType.BURN, 3, guard);

		EncounterStats e = tracker.current();
		assertEquals(35, e.dot.total);
		assertEquals(3.5, e.dot.dps, DELTA);
		assertEquals(Integer.valueOf(30), e.dot.byType.get(DotType.VENOM));
		assertEquals(Integer.valueOf(5), e.dot.byType.get(DotType.BURN));
		assertEquals(DotType.VENOM, e.dot.sources.get(0).type);
		assertEquals(2, e.dot.sources.get(1).getTicks());

		assertEquals(20, e.totalDamage);
		assertEquals(2.0, e.dps, DELTA);
		assertEquals(10, e.maxHit);
		assertEquals(2, e.player("Me").getSwings());
	}

	@Test
	public void shieldDamageStaysOutOfEveryOtherTotal() throws Exception
	{
		tracker.addShieldDamage(2, guard);
		attack(0, guard);
		attack(10_000, guard);
		tracker.addShieldDamage(25, guard);
		tracker.addShieldDamage(4, guard);
		tracker.addShieldDamage(9, otherGuard);
		// Shown apart even when others are on the target, since it claims no owner.
		tracker.markShared(guard);
		tracker.addShieldDamage(2, guard);

		EncounterStats e = tracker.current();
		assertEquals(31, e.shieldDamage);
		assertEquals(20, e.totalDamage);
		assertEquals(10, e.maxHit);
		assertEquals(2, e.player("Me").getSwings());
		assertEquals(10_000, e.durationMs);

		Filepath file = new EncounterLog(Filepath.Unchecked.getRooted(folder.getRoot().toPath()), new Gson()).append(tracker.end(11_000));
		assertTrue(Files.readAllLines(Filepath.Unchecked.getPath(file), StandardCharsets.UTF_8).get(0).contains("\"shieldDamage\":31"));
		attack(20_000, guard);
		assertEquals(0, tracker.current().shieldDamage);
	}

	@Test
	public void onlyCreaturesYouAttackedCount()
	{
		attack(0, guard);
		dot(1000, DotType.POISON, 5, otherGuard);

		assertEquals(0, dotTotal());
	}

	@Test
	public void dotNeverStartsOrExtendsAFight()
	{
		dot(0, DotType.POISON, 5, guard);
		assertNull(tracker.current());

		attack(1000, guard);
		dot(9000, DotType.POISON, 5, guard);

		assertEquals(0, tracker.current().durationMs);
		assertEquals(16_000, tracker.expire(16_000, 15_000) == null ? 0 : tracker.endedAt());
	}

	@Test
	public void anotherPlayersHitStopsTheCountFromThenOn()
	{
		attack(0, guard);
		dot(1000, DotType.POISON, 5, guard);
		tracker.markShared(guard);
		dot(2000, DotType.POISON, 7, guard);

		assertEquals(5, dotTotal());
		tracker.addDot(new DotHit(3000, "Guard", DotType.POISON, 7), guard, false);
		assertEquals(12, dotTotal());
	}

	@Test
	public void aCreatureHitByOthersBeforeTheFightStaysShared()
	{
		tracker.markShared(guard);
		attack(0, guard);
		dot(1000, DotType.POISON, 5, guard);

		assertEquals(0, dotTotal());
	}

	@Test
	public void aNewFightNeedsANewAttack()
	{
		attack(0, guard);
		tracker.end(1000);
		attack(2000, otherGuard);
		dot(3000, DotType.POISON, 5, guard);

		assertEquals(0, dotTotal());
	}

	@Test
	public void aCreatureThatLeftIsForgotten()
	{
		attack(0, guard);
		tracker.markShared(guard);
		tracker.forget(guard);
		dot(1000, DotType.POISON, 5, guard);
		assertEquals(0, dotTotal());

		attack(2000, guard);
		dot(3000, DotType.POISON, 5, guard);
		assertEquals(5, dotTotal());
	}

	@Test
	public void finishedFightsKeepAndLogTheirDot() throws Exception
	{
		attack(0, guard);
		dot(1000, DotType.VENOM, 6, guard);
		EncounterStats finished = tracker.end(2000);
		attack(3000, guard);

		assertEquals(6, finished.dot.total);
		assertEquals(0, dotTotal());
		Filepath file = new EncounterLog(Filepath.Unchecked.getRooted(folder.getRoot().toPath()), new Gson()).append(finished);
		String line = Files.readAllLines(Filepath.Unchecked.getPath(file), StandardCharsets.UTF_8).get(0);
		assertTrue(line.contains("\"dotDamage\":6"));
		assertTrue(line.contains("\"type\":\"VENOM\""));
	}
}
