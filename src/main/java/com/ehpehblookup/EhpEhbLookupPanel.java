package com.ehpehblookup;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.text.DecimalFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ScheduledExecutorService;
import java.util.regex.Pattern;
import javax.inject.Inject;
import javax.inject.Singleton;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import net.runelite.client.ui.ColorScheme;
import net.runelite.client.ui.FontManager;
import net.runelite.client.ui.PluginPanel;
import net.runelite.client.util.ImageUtil;
import net.runelite.client.util.LinkBrowser;

@Singleton
public class EhpEhbLookupPanel extends PluginPanel
{
	private static final Pattern VALID_NAME = Pattern.compile("^[A-Za-z0-9 _\\-]{1,12}$");
	private static final DecimalFormat NUMBER = new DecimalFormat("#,##0.0");

	private final EhpEhbLookupConfig config;
	private final WiseOldManProvider wiseOldMan;
	private final TempleOsrsProvider templeOsrs;
	private final ScheduledExecutorService executor;

	private final Map<String, ProviderResult> cache = new ConcurrentHashMap<>();

	private final JTextField searchBar = new JTextField();
	private final JPanel resultsPanel = new JPanel();

	private Runnable selfLookupAction = () -> { };

	@Inject
	EhpEhbLookupPanel(
		EhpEhbLookupConfig config,
		WiseOldManProvider wiseOldMan,
		TempleOsrsProvider templeOsrs,
		ScheduledExecutorService executor)
	{
		super();
		this.config = config;
		this.wiseOldMan = wiseOldMan;
		this.templeOsrs = templeOsrs;
		this.executor = executor;

		setLayout(new BorderLayout(0, 8));

		searchBar.setPreferredSize(new Dimension(PluginPanel.PANEL_WIDTH - 20, 30));
		searchBar.setBackground(ColorScheme.DARKER_GRAY_COLOR);
		searchBar.setForeground(Color.WHITE);
		searchBar.setCaretColor(Color.WHITE);
		searchBar.setFont(FontManager.getRunescapeFont());
		searchBar.setToolTipText("Type a player name and press Enter");
		searchBar.setBorder(BorderFactory.createCompoundBorder(
			BorderFactory.createLineBorder(ColorScheme.MEDIUM_GRAY_COLOR),
			BorderFactory.createEmptyBorder(0, 8, 0, 8)));
		searchBar.addActionListener(e -> lookup(searchBar.getText()));

		JButton selfButton = new JButton("Look up my account");
		selfButton.setFocusable(false);
		selfButton.addActionListener(e -> selfLookupAction.run());

		JPanel top = new JPanel(new BorderLayout(0, 6));
		top.setBackground(ColorScheme.DARK_GRAY_COLOR);
		top.add(searchBar, BorderLayout.NORTH);
		top.add(selfButton, BorderLayout.SOUTH);
		add(top, BorderLayout.NORTH);

		resultsPanel.setLayout(new BoxLayout(resultsPanel, BoxLayout.Y_AXIS));
		resultsPanel.setBackground(ColorScheme.DARK_GRAY_COLOR);

		JPanel center = new JPanel(new BorderLayout());
		center.setBackground(ColorScheme.DARK_GRAY_COLOR);
		center.add(resultsPanel, BorderLayout.NORTH);
		add(center, BorderLayout.CENTER);

		showMessage("Search a player name to see their EHP and EHB.");
	}

	void setSelfLookupAction(Runnable action)
	{
		this.selfLookupAction = action;
	}

	/** Safe to call from any thread. */
	public void showMessage(String message)
	{
		if (!SwingUtilities.isEventDispatchThread())
		{
			SwingUtilities.invokeLater(() -> showMessage(message));
			return;
		}
		resultsPanel.removeAll();
		resultsPanel.add(mutedLabel(message));
		resultsPanel.revalidate();
		resultsPanel.repaint();
	}

	/** Safe to call from any thread. */
	public void lookup(String rawName)
	{
		if (!SwingUtilities.isEventDispatchThread())
		{
			SwingUtilities.invokeLater(() -> lookup(rawName));
			return;
		}

		String name = rawName == null ? "" : rawName.replace('\u00A0', ' ').trim();
		if (!VALID_NAME.matcher(name).matches())
		{
			showMessage("Enter a valid RuneScape name: 1 to 12 letters, numbers, spaces, hyphens or underscores.");
			return;
		}
		searchBar.setText(name);

		List<StatsProvider> providers = new ArrayList<>();
		if (config.wiseOldMan())
		{
			providers.add(wiseOldMan);
		}
		if (config.templeOsrs())
		{
			providers.add(templeOsrs);
		}
		if (providers.isEmpty())
		{
			showMessage("Turn on at least one site in the plugin settings.");
			return;
		}

		resultsPanel.removeAll();

		JLabel header = new JLabel(name);
		header.setFont(FontManager.getRunescapeBoldFont());
		header.setForeground(Color.WHITE);
		header.setAlignmentX(LEFT_ALIGNMENT);
		resultsPanel.add(header);
		resultsPanel.add(Box.createVerticalStrut(8));

		RankCard rankCard = null;
		if (config.wiseOldMan() && config.clanRank())
		{
			rankCard = new RankCard();
			rankCard.setVisible(false);
			resultsPanel.add(rankCard);
		}
		final RankCard rankCardRef = rankCard;

		for (StatsProvider provider : providers)
		{
			Card card = new Card(provider.getName(), provider.getProfileUrl(name));
			card.setLoading();
			resultsPanel.add(card);
			resultsPanel.add(Box.createVerticalStrut(8));

			executor.submit(() ->
			{
				ProviderResult result = fetchCached(provider, name);
				SwingUtilities.invokeLater(() ->
				{
					card.setResult(result);
					if (rankCardRef != null && provider == wiseOldMan)
					{
						rankCardRef.setResult(result);
					}
				});
			});
		}

		resultsPanel.revalidate();
		resultsPanel.repaint();
	}

	private ProviderResult fetchCached(StatsProvider provider, String name)
	{
		String key = provider.getName() + "|" + name.toLowerCase(Locale.ROOT).replace('_', ' ').replace('-', ' ');
		long maxAgeMillis = Math.max(1, config.cacheMinutes()) * 60_000L;

		ProviderResult cached = cache.get(key);
		if (cached != null && System.currentTimeMillis() - cached.getFetchedAtMillis() < maxAgeMillis)
		{
			return cached;
		}

		ProviderResult fresh = provider.fetch(name);
		if (fresh.getStatus() == ProviderResult.Status.OK)
		{
			cache.put(key, fresh);
		}
		return fresh;
	}

	private static JLabel mutedLabel(String text)
	{
		JLabel label = new JLabel("<html><body style='width:170px'>" + escape(text) + "</body></html>");
		label.setForeground(ColorScheme.LIGHT_GRAY_COLOR);
		label.setAlignmentX(LEFT_ALIGNMENT);
		return label;
	}

	private static String escape(String s)
	{
		return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
	}

	private static String format(Double value)
	{
		return value == null ? "N/A" : NUMBER.format(value);
	}

	private static final Map<ClanRank, BufferedImage> RANK_ICONS = new ConcurrentHashMap<>();

	private static BufferedImage rankIcon(ClanRank rank)
	{
		BufferedImage cached = RANK_ICONS.get(rank);
		if (cached != null)
		{
			return cached;
		}
		try
		{
			BufferedImage loaded = ImageUtil.loadImageResource(EhpEhbLookupPanel.class, "ranks/" + rank.getIconFile());
			if (loaded != null)
			{
				RANK_ICONS.put(rank, loaded);
			}
			return loaded;
		}
		catch (RuntimeException e)
		{
			// Missing icon: the rank card still shows without it.
			return null;
		}
	}

	private static String wholeHours(int hours)
	{
		return String.format(Locale.ROOT, "%,d", hours);
	}

	/** Shows the clan rank earned from Wise Old Man's combined EHP + EHB. Hidden until there is data. */
	private static class RankCard extends JPanel
	{
		private final JPanel card = new JPanel(new BorderLayout(0, 6));
		private final JPanel body = new JPanel();

		RankCard()
		{
			setLayout(new BorderLayout());
			setOpaque(false);
			setBorder(BorderFactory.createEmptyBorder(0, 0, 8, 0));
			setAlignmentX(LEFT_ALIGNMENT);

			card.setBackground(ColorScheme.DARKER_GRAY_COLOR);
			card.setBorder(BorderFactory.createEmptyBorder(8, 10, 8, 10));

			JLabel title = new JLabel("Clan rank");
			title.setFont(FontManager.getRunescapeBoldFont());
			title.setForeground(ColorScheme.BRAND_ORANGE);
			card.add(title, BorderLayout.NORTH);

			body.setLayout(new BoxLayout(body, BoxLayout.Y_AXIS));
			body.setOpaque(false);
			card.add(body, BorderLayout.CENTER);
			add(card, BorderLayout.CENTER);
		}

		void setResult(ProviderResult result)
		{
			Double combined = result.getStatus() == ProviderResult.Status.OK ? result.getCombined() : null;
			if (combined == null)
			{
				setVisible(false);
				return;
			}

			ClanRank rank = ClanRank.forHours(combined);
			ClanRank next = rank == null ? ClanRank.values()[0] : rank.next();

			body.removeAll();

			JPanel line = new JPanel(new BorderLayout(8, 0));
			line.setOpaque(false);
			line.setAlignmentX(LEFT_ALIGNMENT);

			if (rank != null)
			{
				BufferedImage icon = rankIcon(rank);
				if (icon != null)
				{
					line.add(new JLabel(new ImageIcon(icon)), BorderLayout.WEST);
				}
			}

			JPanel text = new JPanel();
			text.setLayout(new BoxLayout(text, BoxLayout.Y_AXIS));
			text.setOpaque(false);

			JLabel name = new JLabel(rank == null ? "No rank yet" : rank.getDisplayName());
			name.setFont(FontManager.getRunescapeBoldFont());
			name.setForeground(Color.WHITE);
			text.add(name);

			JLabel hours = new JLabel(format(combined) + " combined hours");
			hours.setForeground(ColorScheme.LIGHT_GRAY_COLOR);
			text.add(hours);

			line.add(text, BorderLayout.CENTER);
			body.add(line);

			String nextText = next == null
				? "Top rank reached"
				: "Next: " + next.getDisplayName() + " at " + wholeHours(next.getRequiredHours())
				+ " (" + format(next.getRequiredHours() - combined) + " to go)";
			body.add(Box.createVerticalStrut(6));
			body.add(mutedLabel(nextText));

			setVisible(true);
			body.revalidate();
			revalidate();
			repaint();
			if (getParent() != null)
			{
				getParent().revalidate();
				getParent().repaint();
			}
		}
	}

	/** One box per website. */
	private static class Card extends JPanel
	{
		private final JPanel body = new JPanel();

		Card(String siteName, String profileUrl)
		{
			setLayout(new BorderLayout(0, 6));
			setBackground(ColorScheme.DARKER_GRAY_COLOR);
			setBorder(BorderFactory.createEmptyBorder(8, 10, 8, 10));
			setAlignmentX(LEFT_ALIGNMENT);

			JLabel title = new JLabel(siteName);
			title.setFont(FontManager.getRunescapeBoldFont());
			title.setForeground(ColorScheme.BRAND_ORANGE);
			title.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
			title.setToolTipText("Open on " + siteName);
			title.addMouseListener(new MouseAdapter()
			{
				@Override
				public void mouseClicked(MouseEvent e)
				{
					LinkBrowser.browse(profileUrl);
				}
			});
			add(title, BorderLayout.NORTH);

			body.setLayout(new BoxLayout(body, BoxLayout.Y_AXIS));
			body.setOpaque(false);
			add(body, BorderLayout.CENTER);
		}

		void setLoading()
		{
			body.removeAll();
			body.add(mutedLabel("Loading..."));
			refresh();
		}

		void setResult(ProviderResult result)
		{
			body.removeAll();
			if (result.getStatus() == ProviderResult.Status.OK)
			{
				body.add(row("EHP", format(result.getEhp()), false));
				body.add(Box.createVerticalStrut(2));
				body.add(row("EHB", format(result.getEhb()), false));
				body.add(Box.createVerticalStrut(6));
				body.add(row("EHP + EHB", format(result.getCombined()), true));
			}
			else
			{
				body.add(mutedLabel(result.getMessage()));
			}
			refresh();
		}

		private void refresh()
		{
			body.revalidate();
			revalidate();
			repaint();
			if (getParent() != null)
			{
				getParent().revalidate();
				getParent().repaint();
			}
		}

		private static JPanel row(String label, String value, boolean emphasised)
		{
			JPanel row = new JPanel(new BorderLayout());
			row.setOpaque(false);
			row.setAlignmentX(LEFT_ALIGNMENT);

			JLabel left = new JLabel(label);
			JLabel right = new JLabel(value);
			Font font = emphasised ? FontManager.getRunescapeBoldFont() : FontManager.getRunescapeFont();
			left.setFont(font);
			right.setFont(font);
			left.setForeground(emphasised ? Color.WHITE : ColorScheme.LIGHT_GRAY_COLOR);
			right.setForeground(emphasised ? ColorScheme.BRAND_ORANGE : Color.WHITE);

			row.add(left, BorderLayout.WEST);
			row.add(right, BorderLayout.EAST);
			return row;
		}
	}
}
