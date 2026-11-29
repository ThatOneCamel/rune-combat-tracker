package com.runecombattracker.debug;

import com.google.gson.Gson;
import java.io.File;
import java.io.IOException;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardOpenOption;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** One recording, as a JSON-lines file. */
class DebugLogFile
{
	private static final Logger logger = LoggerFactory.getLogger(DebugLogFile.class);
	private static final DateTimeFormatter STAMP = DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss");

	private final File file;
	private final Gson gson;

	DebugLogFile(File directory, long startTime, Gson gson)
	{
		this.file = new File(directory,
			"debug_" + STAMP.format(Instant.ofEpochMilli(startTime).atZone(ZoneId.systemDefault())) + ".jsonl");
		this.gson = gson;
	}

	File getFile()
	{
		return file;
	}

	synchronized void append(List<Map<String, Object>> lines)
	{
		try
		{
			Files.createDirectories(file.getParentFile().toPath());
			try (Writer out = Files.newBufferedWriter(file.toPath(), StandardCharsets.UTF_8,
				StandardOpenOption.CREATE, StandardOpenOption.APPEND))
			{
				for (Map<String, Object> line : lines)
				{
					out.write(gson.toJson(line));
					out.write('\n');
				}
			}
		}
		catch (IOException e)
		{
			logger.warn("Could not write the combat debug log", e);
		}
	}
}
