package com.runecombattracker.party;

import java.util.List;
import net.runelite.client.party.messages.PartyMemberMessage;

/**
 * The sender's own hits from one game tick. The party server identifies messages by simple class
 * name, so the name is prefixed to stay clear of other plugins.
 */
public class RctHitsUpdate extends PartyMemberMessage
{
	private final List<Entry> hits;

	public RctHitsUpdate(List<Entry> hits)
	{
		this.hits = hits;
	}

	public List<Entry> getHits()
	{
		return hits;
	}

	public static final class Entry
	{
		private final String target;
		private final int amount;
		private final boolean maxRoll;

		public Entry(String target, int amount, boolean maxRoll)
		{
			this.maxRoll = maxRoll;
			this.target = target;
			this.amount = amount;
		}

		public String getTarget()
		{
			return target;
		}

		public int getAmount()
		{
			return amount;
		}

		public boolean isMaxRoll()
		{
			return maxRoll;
		}
	}
}
