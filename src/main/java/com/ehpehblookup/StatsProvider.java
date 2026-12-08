package com.ehpehblookup;

/**
 * One website that can report a player's EHP and EHB.
 * Add a new site by implementing this and registering it in {@link EhpEhbLookupPanel}.
 */
public interface StatsProvider
{
	String USER_AGENT = "EHP-EHB-Lookup/1.0 (+https://github.com/20pc-Nugget/devclient)";

	String getName();

	/** Link to the player's page on the site, opened when the site title is clicked. */
	String getProfileUrl(String username);

	/** Blocking network call. Never call on the client or Swing thread. Must not throw. */
	ProviderResult fetch(String username);
}
