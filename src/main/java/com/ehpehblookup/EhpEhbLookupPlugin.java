package com.ehpehblookup;

import com.google.inject.Provides;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import javax.inject.Inject;
import net.runelite.api.Client;
import net.runelite.api.Player;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginDescriptor;
import net.runelite.client.ui.ClientToolbar;
import net.runelite.client.ui.NavigationButton;

@PluginDescriptor(
	name = "EHP & EHB Lookup",
	description = "Side panel that shows a player's EHP and EHB from Wise Old Man and TempleOSRS",
	tags = {"ehp", "ehb", "wise old man", "temple", "efficiency", "lookup"}
)
public class EhpEhbLookupPlugin extends Plugin
{
	@Inject
	private Client client;

	@Inject
	private ClientThread clientThread;

	@Inject
	private ClientToolbar clientToolbar;

	@Inject
	private EhpEhbLookupPanel panel;

	private NavigationButton navButton;

	@Override
	protected void startUp()
	{
		panel.setSelfLookupAction(this::lookupSelf);

		navButton = NavigationButton.builder()
			.tooltip("EHP & EHB Lookup")
			.icon(createIcon())
			.priority(8)
			.panel(panel)
			.build();
		clientToolbar.addNavigation(navButton);
	}

	@Override
	protected void shutDown()
	{
		clientToolbar.removeNavigation(navButton);
	}

	@Provides
	EhpEhbLookupConfig provideConfig(ConfigManager configManager)
	{
		return configManager.getConfig(EhpEhbLookupConfig.class);
	}

	private void lookupSelf()
	{
		clientThread.invoke(() ->
		{
			Player local = client.getLocalPlayer();
			String name = local == null ? null : local.getName();
			if (name == null)
			{
				panel.showMessage("Log in to look up your own account.");
			}
			else
			{
				panel.lookup(name);
			}
		});
	}

	private static BufferedImage createIcon()
	{
		BufferedImage image = new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB);
		Graphics2D g = image.createGraphics();
		g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
		g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
		g.setColor(new Color(0xFF981F));
		g.fillRoundRect(0, 0, 16, 16, 5, 5);
		g.setColor(Color.BLACK);
		g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 9));
		g.drawString("EH", 1, 12);
		g.dispose();
		return image;
	}
}
