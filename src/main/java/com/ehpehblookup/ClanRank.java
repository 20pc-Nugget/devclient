package com.ehpehblookup;

/**
 * In-game clan ranks, awarded by combined EHP + EHB hours.
 */
enum ClanRank
{
	FISH("Fish", 250, "fish.png"),
	BRONZE_SCIMMY("Bronze Scimmy", 350, "bronze.png"),
	STEEL_SCIMMY("Steel Scimmy", 600, "steel.png"),
	MITH_SCIMMY("Mith Scimmy", 1000, "mith.png"),
	ADDY_SCIMMY("Addy Scimmy", 1500, "addy.png"),
	RUNE_SCIMMY("Rune Scimmy", 2250, "rune.png"),
	DRAGON_SCIMMY("Dragon Scimmy", 3000, "dragon.png"),
	BLACK_SCIMMY("Black Scimmy", 5000, "black.png");

	private final String displayName;
	private final int requiredHours;
	private final String iconFile;

	ClanRank(String displayName, int requiredHours, String iconFile)
	{
		this.displayName = displayName;
		this.requiredHours = requiredHours;
		this.iconFile = iconFile;
	}

	String getDisplayName()
	{
		return displayName;
	}

	int getRequiredHours()
	{
		return requiredHours;
	}

	String getIconFile()
	{
		return iconFile;
	}

	/** The highest rank earned with this many combined hours, or null if below the first rank. */
	static ClanRank forHours(double combinedHours)
	{
		ClanRank best = null;
		for (ClanRank rank : values())
		{
			if (combinedHours >= rank.requiredHours)
			{
				best = rank;
			}
		}
		return best;
	}

	/** The rank after this one, or null at the top. */
	ClanRank next()
	{
		int i = ordinal() + 1;
		return i < values().length ? values()[i] : null;
	}
}
