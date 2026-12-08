package com.ehpehblookup;

/**
 * The outcome of asking one website about one player.
 */
public final class ProviderResult
{
	public enum Status
	{
		OK,
		NOT_FOUND,
		ERROR
	}

	private final Status status;
	private final Double ehp;
	private final Double ehb;
	private final String message;
	private final long fetchedAtMillis;

	private ProviderResult(Status status, Double ehp, Double ehb, String message)
	{
		this.status = status;
		this.ehp = ehp;
		this.ehb = ehb;
		this.message = message;
		this.fetchedAtMillis = System.currentTimeMillis();
	}

	public static ProviderResult ok(Double ehp, Double ehb)
	{
		return new ProviderResult(Status.OK, ehp, ehb, null);
	}

	public static ProviderResult notFound(String message)
	{
		return new ProviderResult(Status.NOT_FOUND, null, null, message);
	}

	public static ProviderResult error(String message)
	{
		return new ProviderResult(Status.ERROR, null, null, message);
	}

	public Status getStatus()
	{
		return status;
	}

	/** May be null if the site did not return a value. */
	public Double getEhp()
	{
		return ehp;
	}

	/** May be null if the site did not return a value. */
	public Double getEhb()
	{
		return ehb;
	}

	/** EHP + EHB, or null unless both values are known. */
	public Double getCombined()
	{
		return ehp != null && ehb != null ? ehp + ehb : null;
	}

	public String getMessage()
	{
		return message;
	}

	public long getFetchedAtMillis()
	{
		return fetchedAtMillis;
	}
}
