package com.runecombattracker.tracking;

import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * Works out which ammunition was used between two game ticks.
 *
 * <p>An item counts as used when the amount carried falls and the amount equipped changes too: it
 * falls when firing, or rises when something is fired on the tick it is equipped. Unequipping or
 * swapping gear keeps the carried amount the same, and dropping or banking spare ammunition leaves
 * the equipped amount alone.
 */
public class AmmoCounter
{
	/** No attack spends this many, so a bigger fall is something else, such as banking or death. */
	static final int MAX_PER_TICK = 4;

	private Map<Integer, Integer> lastEquipped;
	private Map<Integer, Integer> lastCarried;

	/**
	 * @param equipped quantity by item id in the slots that spend ammunition, quiver included
	 * @param carried quantity by item id equipped or in the inventory, quiver included
	 * @return quantity used by item id since the last call
	 */
	public Map<Integer, Integer> update(Map<Integer, Integer> equipped, Map<Integer, Integer> carried)
	{
		Map<Integer, Integer> used = Collections.emptyMap();
		if (lastEquipped != null)
		{
			Set<Integer> ids = new HashSet<>(lastEquipped.keySet());
			ids.addAll(equipped.keySet());
			for (int id : ids)
			{
				int change = equipped.getOrDefault(id, 0) - lastEquipped.getOrDefault(id, 0);
				int gone = lastCarried.getOrDefault(id, 0) - carried.getOrDefault(id, 0);
				// A rise with less carried means some was fired on the tick it was equipped.
				int count = change > 0 ? gone : Math.min(-change, gone);
				if (count > 0 && count <= MAX_PER_TICK)
				{
					if (used.isEmpty())
					{
						used = new HashMap<>();
					}
					used.put(id, count);
				}
			}
		}
		lastEquipped = new HashMap<>(equipped);
		lastCarried = new HashMap<>(carried);
		return used;
	}

	public void reset()
	{
		lastEquipped = null;
		lastCarried = null;
	}
}
