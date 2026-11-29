package com.runecombattracker.debug;

import com.google.gson.Gson;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import static org.junit.Assert.assertEquals;

public class DebugLogFileTest
{
	@Rule
	public TemporaryFolder folder = new TemporaryFolder();

	@Test
	public void batchesAreAppendedOneLineEach() throws Exception
	{
		DebugLogFile log = new DebugLogFile(new File(folder.getRoot(), "debug"), 0, new Gson());
		Map<String, Object> line = Collections.singletonMap("type", "tick");

		log.append(Collections.singletonList(line));
		log.append(Collections.singletonList(line));

		List<String> lines = Files.readAllLines(log.getFile().toPath(), StandardCharsets.UTF_8);
		assertEquals(2, lines.size());
		assertEquals("{\"type\":\"tick\"}", lines.get(1));
	}
}
