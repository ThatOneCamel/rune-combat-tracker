package com.runecombattracker.tracking;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import net.runelite.api.Prayer;

/**
 * A combat style whose attacks can be recognised, with the prayers that raise its damage or
 * accuracy. Only attacks seen in recorded fights are listed; others are not counted at all.
 */
public enum AttackStyle
{
	RANGED("Ranged",
		new int[]{7552}, // crossbows
		Prayer.SHARP_EYE, Prayer.HAWK_EYE, Prayer.EAGLE_EYE, Prayer.DEADEYE, Prayer.RIGOUR),
	MAGIC("Magic",
		new int[]{11430}, // Twinflame staff
		Prayer.MYSTIC_WILL, Prayer.MYSTIC_LORE, Prayer.MYSTIC_MIGHT, Prayer.MYSTIC_VIGOUR, Prayer.AUGURY);

	private final String label;
	private final int[] animations;
	public final List<Prayer> prayers;

	AttackStyle(String label, int[] animations, Prayer... prayers)
	{
		this.label = label;
		this.animations = animations;
		this.prayers = Collections.unmodifiableList(Arrays.asList(prayers));
	}

	/** The style of the attack an animation shows, or null if it is not a recognised attack. */
	public static AttackStyle ofAnimation(int animation)
	{
		for (AttackStyle style : values())
		{
			for (int known : style.animations)
			{
				if (known == animation)
				{
					return style;
				}
			}
		}
		return null;
	}

	@Override
	public String toString()
	{
		return label;
	}
}
