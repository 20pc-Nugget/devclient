package com.ehpehblookup;

import net.runelite.client.config.Config;
import net.runelite.client.config.ConfigGroup;
import net.runelite.client.config.ConfigItem;
import net.runelite.client.config.Range;

@ConfigGroup("ehpehblookup")
public interface EhpEhbLookupConfig extends Config
{
	@ConfigItem(
		keyName = "wiseOldMan",
		name = "Wise Old Man",
		description = "Show EHP and EHB from Wise Old Man",
		position = 1
	)
	default boolean wiseOldMan()
	{
		return true;
	}

	@ConfigItem(
		keyName = "templeOsrs",
		name = "TempleOSRS",
		description = "Show EHP and EHB from TempleOSRS",
		position = 2
	)
	default boolean templeOsrs()
	{
		return true;
	}

	@Range(min = 1, max = 60)
	@ConfigItem(
		keyName = "cacheMinutes",
		name = "Cache results (minutes)",
		description = "Reuse a successful lookup for this long instead of contacting the sites again. TempleOSRS asks for no more than about 5 requests per minute.",
		position = 3
	)
	default int cacheMinutes()
	{
		return 5;
	}
}
