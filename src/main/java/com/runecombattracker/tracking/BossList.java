package com.runecombattracker.tracking;

import java.util.Arrays;
import java.util.Collection;
import java.util.HashSet;
import java.util.Set;
import net.runelite.client.hiscore.HiscoreSkill;
import net.runelite.client.hiscore.HiscoreSkillType;

/** Recognises bosses by monster name. */
public final class BossList
{
	/**
	 * Monsters whose names the hiscores do not give, because the entry there names an activity or a
	 * group, as with Barrows, the raids and the Gauntlet.
	 */
	private static final String[] EXTRA_NAMES = {
		// Barrows
		"Ahrim the Blighted", "Dharok the Wretched", "Guthan the Infested", "Karil the Tainted",
		"Torag the Corrupted", "Verac the Defiled",
		// Grotesque Guardians
		"Dusk", "Dawn",
		// The Gauntlet
		"Crystalline Hunllef", "Corrupted Hunllef",
		// Chambers of Xeric
		"Great Olm", "Great Olm (Left claw)", "Great Olm (Right claw)", "Tekton", "Vasa Nistirio", "Vespula",
		"Muttadile", "Vanguard", "Ice demon",
		// Theatre of Blood
		"The Maiden of Sugadinti", "Pestilent Bloat", "Nylocas Vasilias", "Sotetseg", "Xarpus", "Verzik Vitur",
		// Tombs of Amascut
		"Akkha", "Ba-Ba", "Kephri", "Zebak", "Obelisk", "Tumeken's Warden", "Elidinis' Warden",
		//The Fractured Archive
		"Archive Guardian", "Ezekiel", "Bork", "The Smorks", "Moia", "Dreadnoth the Jellied", "Dagon'hai Elder", "Xarth", "Ocellus",
		// Moons of Peril
		"Blood Moon", "Blue Moon", "Eclipse Moon",
		// The Royal Titans
		"Branda the Fire Queen", "Eldric the Ice King",
	};

	private static final Set<String> BUILT_IN = builtIn();

	private static final String ROYAL_TITANS = "Royal Titans";

	private BossList()
	{
	}

	/** Whether this is a boss RuneLite keeps hiscores for, or one of the extras above. */
	public static boolean isKnownBoss(String monster)
	{
		return BUILT_IN.contains(normalize(monster));
	}

	/**
	 * What to call a fight: the shared name of a boss made of several monsters if one of them was
	 * fought, otherwise the given name.
	 *
	 * @param targets everything fought
	 * @param otherwise the name to use for any other fight
	 */
	static String fightName(Collection<String> targets, String otherwise)
	{
		for (String target : targets)
		{
			if (isListed(target, "Branda the Fire Queen,Eldric the Ice King"))
			{
				return ROYAL_TITANS;
			}
		}
		return otherwise;
	}

	/** @param list monster names separated by commas or new lines */
	public static boolean isListed(String monster, String list)
	{
		String wanted = normalize(monster);
		return !wanted.isEmpty()
			&& Arrays.stream(list.split("[,\n]")).anyMatch(name -> normalize(name).equals(wanted));
	}

	/** Ignores case, curly apostrophes, game spacing and a leading "The". */
	private static String normalize(String name)
	{
		String plain = name.replace(' ', ' ').replace('’', '\'').trim().toLowerCase();
		return plain.startsWith("the ") ? plain.substring(4) : plain;
	}

	private static Set<String> builtIn()
	{
		Set<String> names = new HashSet<>();
		for (HiscoreSkill entry : HiscoreSkill.values())
		{
			if (entry.getType() == HiscoreSkillType.BOSS)
			{
				names.add(normalize(entry.getName()));
			}
		}
		for (String name : EXTRA_NAMES)
		{
			names.add(normalize(name));
		}
		return names;
	}
}
