package com.runecombattracker.ui;

import org.junit.Test;
import static org.junit.Assert.assertEquals;

public class DisplayNameTest
{
	@Test
	public void ordinaryNamesAreLeftAlone()
	{
		for (String name : new String[]{"Camel", "Iron Man_9-2", "YOU", "abcdefghijkl", ""})
		{
			assertEquals(name, DisplayName.clean(name));
		}
	}

	@Test
	public void lineBreaksAreRemoved()
	{
		assertEquals("Camel", DisplayName.clean("Camel\n"));
		assertEquals("OneCamel", DisplayName.clean("One\r\nCamel"));
		assertEquals("", DisplayName.clean("\n\n"));
	}

	@Test
	public void namesStopAtTwelveCharacters()
	{
		assertEquals("abcdefghijkl", DisplayName.clean("abcdefghijklmnop"));
		// A cut that lands after a space does not leave it hanging.
		assertEquals("abcdefghijk", DisplayName.clean("abcdefghijk lmnop"));
		// What is removed does not count towards the limit.
		assertEquals("abcdefghijkl", DisplayName.clean("  abc\ndef!ghijkl"));
	}

	@Test
	public void charactersAUsernameCannotHaveAreRemoved()
	{
		assertEquals("Camel", DisplayName.clean("<Camel!>\t"));
		assertEquals("Two Words", DisplayName.clean("Two Words"));
	}
}
