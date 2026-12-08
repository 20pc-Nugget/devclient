package com.ehpehblookup;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import java.util.Map;

final class JsonUtil
{
	private JsonUtil()
	{
	}

	static JsonObject obj(JsonObject parent, String key)
	{
		if (parent == null)
		{
			return null;
		}
		JsonElement e = parent.get(key);
		return e != null && e.isJsonObject() ? e.getAsJsonObject() : null;
	}

	static JsonObject path(JsonObject root, String... keys)
	{
		JsonObject cur = root;
		for (String key : keys)
		{
			cur = obj(cur, key);
			if (cur == null)
			{
				return null;
			}
		}
		return cur;
	}

	static Double number(JsonElement e)
	{
		if (e == null || !e.isJsonPrimitive())
		{
			return null;
		}
		JsonPrimitive p = e.getAsJsonPrimitive();
		if (p.isNumber())
		{
			return p.getAsDouble();
		}
		if (p.isString())
		{
			try
			{
				return Double.parseDouble(p.getAsString().trim());
			}
			catch (NumberFormatException ex)
			{
				return null;
			}
		}
		return null;
	}

	static Double number(JsonObject o, String key)
	{
		return o == null ? null : number(o.get(key));
	}

	static Double numberIgnoreCase(JsonObject o, String key)
	{
		if (o == null || key == null)
		{
			return null;
		}
		for (Map.Entry<String, JsonElement> entry : o.entrySet())
		{
			if (entry.getKey().equalsIgnoreCase(key))
			{
				return number(entry.getValue());
			}
		}
		return null;
	}

	static String string(JsonObject o, String key)
	{
		if (o == null)
		{
			return null;
		}
		JsonElement e = o.get(key);
		if (e == null || !e.isJsonPrimitive())
		{
			return null;
		}
		String s = e.getAsString().trim();
		return s.isEmpty() ? null : s;
	}
}
