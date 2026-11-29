package com.runecombattracker.tracking;

import com.google.gson.Gson;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.StandardOpenOption;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.runelite.client.util.Filepath;

/** Appends finished encounters to one JSON-lines file per day. */
public class EncounterLog
{
	private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("yyyy-MM-dd");

	private final Filepath directory;
	private final Gson gson;

	public EncounterLog(Filepath directory, Gson gson)
	{
		this.directory = directory;
		this.gson = gson;
	}

	public Filepath getDirectory()
	{
		return directory;
	}

	public synchronized Filepath append(EncounterStats encounter) throws IOException
	{
		directory.createDirectories();
		String day = DAY.format(Instant.ofEpochMilli(encounter.startTime).atZone(ZoneId.systemDefault()));
		Filepath file = directory.joinSegment(day + ".jsonl");
		try (Writer out = new OutputStreamWriter(
			file.openOutputStream(StandardOpenOption.CREATE, StandardOpenOption.APPEND), StandardCharsets.UTF_8))
		{
			out.write(gson.toJson(new Record(encounter)));
			out.write('\n');
		}
		return file;
	}

	private static double round(double value)
	{
		return Math.round(value * 100) / 100.0;
	}

	private static final class Record
	{
		final String start;
		final String title;
		final boolean boss;
		final double durationSeconds;
		final int totalDamage;
		final double dps;
		final List<PlayerRecord> players = new ArrayList<>();
		final int prayerLost;
		final int prayerRestored;
		final Map<String, Integer> ammoUsed;
		final Map<String, UptimeRecord> prayerUptime = new LinkedHashMap<>();
		final int shieldDamage;
		final int dotDamage;
		final List<DotRecord> dotHits = new ArrayList<>();

		Record(EncounterStats e)
		{
			start = Instant.ofEpochMilli(e.startTime).toString();
			title = e.title;
			boss = e.boss;
			durationSeconds = e.durationMs / 1000.0;
			totalDamage = e.totalDamage;
			dps = round(e.dps);
			prayerLost = e.resources.prayerLost;
			prayerRestored = e.resources.prayerRestored;
			ammoUsed = e.resources.ammo;
			e.uptime.byStyle.forEach((style, count) ->
				prayerUptime.put(style.name(), new UptimeRecord(count)));
			shieldDamage = e.shieldDamage;
			dotDamage = e.dot.total;
			for (DotHit dot : e.dot.hits)
			{
				dotHits.add(new DotRecord((dot.time - e.startTime) / 1000.0, dot));
			}
			for (PlayerStats p : e.players)
			{
				players.add(new PlayerRecord(p, e.startTime));
			}
		}
	}

	private static final class PlayerRecord
	{
		final String name;
		final String source;
		final int damage;
		final double dps;
		final int maxHit;
		final int swings;
		final int zeroHits;
		final int maxRolls;
		final List<HitRecord> hits = new ArrayList<>();

		PlayerRecord(PlayerStats p, long start)
		{
			name = p.name;
			source = p.source.name();
			damage = p.getDamage();
			dps = round(p.getDps());
			maxHit = p.getMaxHit();
			swings = p.getSwings();
			zeroHits = p.getZeroHits();
			maxRolls = p.getMaxRolls();
			for (Hit hit : p.getHits())
			{
				hits.add(new HitRecord((hit.time - start) / 1000.0, hit.target, hit.amount, hit.maxRoll));
			}
		}
	}

	private static final class DotRecord
	{
		final double at;
		final String target;
		final String type;
		final int amount;

		DotRecord(double at, DotHit dot)
		{
			this.at = at;
			target = dot.target;
			type = dot.type.name();
			amount = dot.amount;
		}
	}

	private static final class UptimeRecord
	{
		final int prayed;
		final int attacks;

		UptimeRecord(PrayerUptime.Count count)
		{
			prayed = count.getPrayed();
			attacks = count.getAttacks();
		}
	}

	private static final class HitRecord
	{
		final double at;
		final String target;
		final int amount;
		final boolean maxRoll;

		HitRecord(double at, String target, int amount, boolean maxRoll)
		{
			this.maxRoll = maxRoll;
			this.at = at;
			this.target = target;
			this.amount = amount;
		}
	}
}
