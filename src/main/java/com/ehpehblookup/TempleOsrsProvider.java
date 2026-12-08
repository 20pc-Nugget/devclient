package com.ehpehblookup;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import javax.inject.Inject;
import javax.inject.Singleton;
import okhttp3.HttpUrl;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;

/**
 * TempleOSRS player stats endpoint. Docs: https://www.templeosrs.com/api_doc.php
 * The player must already be tracked on TempleOSRS; the API does not start tracking.
 * Uses the player's "primary" EHP/EHB type (main, ironman, etc.) when the site reports one.
 */
@Singleton
public class TempleOsrsProvider implements StatsProvider
{
	private static final String API = "https://templeosrs.com/api/player_stats.php";
	private static final String USER_AGENT = "RuneLite EHP-EHB-Lookup plugin";

	private final OkHttpClient http;

	@Inject
	TempleOsrsProvider(OkHttpClient http)
	{
		this.http = http;
	}

	@Override
	public String getName()
	{
		return "TempleOSRS";
	}

	@Override
	public String getProfileUrl(String username)
	{
		return "https://www.templeosrs.com/player/overview.php?player="
			+ URLEncoder.encode(username, StandardCharsets.UTF_8);
	}

	@Override
	public ProviderResult fetch(String username)
	{
		try
		{
			HttpUrl url = HttpUrl.parse(API).newBuilder()
				.addQueryParameter("player", username)
				.addQueryParameter("bosses", "1")
				.build();

			Request request = new Request.Builder().url(url).header("User-Agent", USER_AGENT).get().build();
			try (Response response = http.newCall(request).execute())
			{
				if (response.code() == 429)
				{
					return ProviderResult.error("TempleOSRS is rate limiting requests. Try again shortly.");
				}
				if (response.body() == null)
				{
					return ProviderResult.error("TempleOSRS returned an empty response.");
				}
				String body = response.body().string();
				if (!response.isSuccessful() && response.code() != 404)
				{
					return ProviderResult.error("TempleOSRS returned an error (HTTP " + response.code() + ").");
				}
				return parse(body);
			}
		}
		catch (IOException | RuntimeException e)
		{
			return ProviderResult.error("Could not reach TempleOSRS.");
		}
	}

	private ProviderResult parse(String body)
	{
		try
		{
			JsonObject root = new JsonParser().parse(body).getAsJsonObject();

			JsonElement error = root.get("error");
			if (error != null)
			{
				return ProviderResult.notFound("Not tracked on TempleOSRS yet. Update the player on templeosrs.com first.");
			}

			JsonObject data = JsonUtil.obj(root, "data");
			if (data == null)
			{
				return ProviderResult.error("Unexpected response from TempleOSRS.");
			}

			int gameMode = gameMode(data);
			Double ehp = pick(data, gameMode, "Primary_ehp", "Ehp", "ehp");
			Double ehb = pick(data, gameMode, "Primary_ehb", "Ehb", "ehb");

			if (ehp == null && ehb == null)
			{
				return ProviderResult.notFound("No EHP/EHB data found on TempleOSRS for this player.");
			}
			return ProviderResult.ok(ehp, ehb);
		}
		catch (RuntimeException e)
		{
			return ProviderResult.error("Unexpected response from TempleOSRS.");
		}
	}

	/** 0 = main, 1 = ironman, 2 = ultimate ironman, 3 = hardcore ironman. Unknown reads as main. */
	private static int gameMode(JsonObject data)
	{
		JsonObject info = JsonUtil.obj(data, "info");
		Double mode = JsonUtil.numberIgnoreCase(info, "Game mode");
		if (mode == null)
		{
			mode = JsonUtil.numberIgnoreCase(info, "game_mode");
		}
		return mode == null ? 0 : mode.intValue();
	}

	/**
	 * Finds the EHP or EHB figure that matches the player's account type.
	 * Tries the site's own "primary" field first, then the ironman-specific fields by game mode.
	 * For ironmen it never falls back to the main-account figure, because that would be the wrong number;
	 * it returns null (shown as N/A) instead.
	 */
	private static Double pick(JsonObject data, int gameMode, String primaryKeyField, String mainField, String suffix)
	{
		String primary = JsonUtil.string(data, primaryKeyField);
		if (primary != null)
		{
			String[] tries = {primary, primary + "_" + suffix, suffix + "_" + primary};
			for (String t : tries)
			{
				Double v = JsonUtil.numberIgnoreCase(data, t);
				if (v != null)
				{
					return v;
				}
			}
		}

		String prefix = null;
		if (gameMode == 1 || gameMode == 3)
		{
			prefix = "im";
		}
		else if (gameMode == 2)
		{
			prefix = "uim";
		}

		if (prefix != null)
		{
			String[] tries = {prefix + "_" + suffix, suffix + "_" + prefix, prefix + suffix};
			for (String t : tries)
			{
				Double v = JsonUtil.numberIgnoreCase(data, t);
				if (v != null)
				{
					return v;
				}
			}
			return null;
		}

		return JsonUtil.numberIgnoreCase(data, mainField);
	}
}
