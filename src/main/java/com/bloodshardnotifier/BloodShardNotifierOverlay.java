package com.bloodshardnotifier;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.Polygon;
import javax.inject.Inject;
import net.runelite.api.Client;
import net.runelite.api.Perspective;
import net.runelite.api.WorldView;
import net.runelite.api.coords.LocalPoint;
import net.runelite.api.coords.WorldPoint;
import net.runelite.client.ui.FontManager;
import net.runelite.client.ui.overlay.Overlay;
import net.runelite.client.ui.overlay.OverlayLayer;
import net.runelite.client.ui.overlay.OverlayPosition;
import net.runelite.client.ui.overlay.OverlayUtil;

class BloodShardNotifierOverlay extends Overlay
{
	private static final Color RED = new Color(220, 20, 20);
	private static final Color RED_FILL = new Color(220, 20, 20, 60);
	private static final String BANNER = "BLOOD SHARD ON THE GROUND!";

	private final Client client;
	private final BloodShardNotifierPlugin plugin;
	private final BloodShardNotifierConfig config;

	@Inject
	BloodShardNotifierOverlay(Client client, BloodShardNotifierPlugin plugin, BloodShardNotifierConfig config)
	{
		this.client = client;
		this.plugin = plugin;
		this.config = config;
		setPosition(OverlayPosition.DYNAMIC);
		setLayer(OverlayLayer.ABOVE_SCENE);
	}

	@Override
	public Dimension render(Graphics2D g)
	{
		if (!plugin.isAlerting())
		{
			return null;
		}

		if (config.highlightTile())
		{
			WorldView wv = client.getTopLevelWorldView();
			for (WorldPoint wp : plugin.getShardTiles())
			{
				if (wp.getPlane() != wv.getPlane())
				{
					continue;
				}
				LocalPoint lp = LocalPoint.fromWorld(wv, wp);
				if (lp == null)
				{
					continue;
				}
				Polygon poly = Perspective.getCanvasTilePoly(client, lp);
				if (poly != null)
				{
					OverlayUtil.renderPolygon(g, poly, RED, RED_FILL, new BasicStroke(3));
				}
			}
		}

		boolean on = (System.currentTimeMillis() / 500) % 2 == 0;
		if (config.flashScreen() && on)
		{
			int x = client.getViewportXOffset();
			int y = client.getViewportYOffset();
			int w = client.getViewportWidth();
			int h = client.getViewportHeight();

			g.setColor(RED);
			g.setStroke(new BasicStroke(8));
			g.drawRect(x + 4, y + 4, w - 8, h - 8);

			g.setFont(FontManager.getRunescapeBoldFont().deriveFont(Font.BOLD, 24f));
			FontMetrics fm = g.getFontMetrics();
			int tx = x + (w - fm.stringWidth(BANNER)) / 2;
			int ty = y + 50;
			g.setColor(Color.BLACK);
			g.drawString(BANNER, tx + 2, ty + 2);
			g.setColor(RED);
			g.drawString(BANNER, tx, ty);
		}

		return null;
	}
}
