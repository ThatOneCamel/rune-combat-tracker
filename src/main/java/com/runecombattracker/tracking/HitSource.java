package com.runecombattracker.tracking;

public enum HitSource
{
	/** The local player. */
	SELF,
	/** A party member who reported the hit. */
	PARTY,
	/** Someone else's hitsplat; the game does not say whose. */
	UNATTRIBUTED
}
