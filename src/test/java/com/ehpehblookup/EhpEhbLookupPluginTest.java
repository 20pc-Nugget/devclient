package com.ehpehblookup;

import net.runelite.client.RuneLite;
import net.runelite.client.externalplugins.ExternalPluginManager;

public class EhpEhbLookupPluginTest
{
	public static void main(String[] args) throws Exception
	{
		ExternalPluginManager.loadBuiltin(EhpEhbLookupPlugin.class);
		RuneLite.main(args);
	}
}
