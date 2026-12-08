package com.ehpehblookup;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import javax.inject.Inject;
import javax.inject.Singleton;
import okhttp3.HttpUrl;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;

/**
 * Wise Old Man public API (v2). Docs: https://docs.wiseoldman.net
 * Looks the player up; if Wise Old Man has never tracked them, asks it to start tracking and reads the result.
 */
@Singleton
public class WiseOldManProvider implements StatsProvider
{
	private static final String API = "https://api.wiseoldman.net/v2/players";
	private static final String USER_AGENT = "RuneLite EHP-EHB-Lookup plugin";
	private static final MediaType JSON = MediaType.parse("application/json");

	private final OkHttpClient http;

	@Inject
	WiseOldManProvider(OkHttpClient http)
	{
		this.http = http;
	}

	@Override
	public String getName()
	{
		return "Wise Old Man";
	}

	@Override
	public String getProfileUrl(String username)
	{
		return "https://wiseoldman.net/players/" + encode(username);
	}

	@Override
	public ProviderResult fetch(String username)
	{
		try
		{
			HttpUrl url = HttpUrl.parse(API).newBuilder().addPathSegment(username).build();

			Request get = new Request.Builder().url(url).header("User-Agent", USER_AGENT).get().build();
			try (Response response = http.newCall(get).execute())
			{
				if (response.code() == 404)
				{
					return trackThenRead(url);
				}
				return handle(response);
			}
		}
		catch (IOException | RuntimeException e)
		{
			return ProviderResult.error("Could not reach Wise Old Man.");
		}
	}

	private ProviderResult trackThenRead(HttpUrl url) throws IOException
	{
		Request post = new Request.Builder()
			.url(url)
			.header("User-Agent", USER_AGENT)
			.post(RequestBody.create(JSON, "{}"))
			.build();
		try (Response response = http.newCall(post).execute())
		{
			if (response.code() == 404)
			{
				return ProviderResult.notFound("Player not found on the OSRS hiscores.");
			}
			return handle(response);
		}
	}

	private ProviderResult handle(Response response) throws IOException
	{
		int code = response.code();
		if (code == 429)
		{
			return ProviderResult.error("Wise Old Man is rate limiting requests. Try again shortly.");
		}
		if (code == 400)
		{
			return ProviderResult.notFound("Wise Old Man rejected that name.");
		}
		if (!response.isSuccessful() || response.body() == null)
		{
			return ProviderResult.error("Wise Old Man returned an error (HTTP " + code + ").");
		}
		return parse(response.body().string());
	}

	private ProviderResult parse(String body)
	{
		try
		{
			JsonObject root = new JsonParser().parse(body).getAsJsonObject();

			Double ehp = null;
			Double ehb = null;

			JsonObject computed = JsonUtil.path(root, "latestSnapshot", "data", "computed");
			if (computed != null)
			{
				ehp = JsonUtil.number(JsonUtil.obj(computed, "ehp"), "value");
				ehb = JsonUtil.number(JsonUtil.obj(computed, "ehb"), "value");
			}
			if (ehp == null)
			{
				ehp = JsonUtil.number(root, "ehp");
			}
			if (ehb == null)
			{
				ehb = JsonUtil.number(root, "ehb");
			}

			if (ehp == null && ehb == null)
			{
				return ProviderResult.notFound("No data yet. Try updating this player on wiseoldman.net.");
			}
			return ProviderResult.ok(ehp, ehb);
		}
		catch (RuntimeException e)
		{
			return ProviderResult.error("Unexpected response from Wise Old Man.");
		}
	}

	private static String encode(String s)
	{
		return URLEncoder.encode(s, StandardCharsets.UTF_8).replace("+", "%20");
	}
}
