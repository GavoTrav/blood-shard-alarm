package com.bloodshardalarm;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.GridLayout;
import java.util.EnumMap;
import java.util.Map;
import java.util.Set;
import java.util.function.BiConsumer;
import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.border.EmptyBorder;
import net.runelite.client.callback.ClientThread;
import net.runelite.api.gameval.ItemID;
import net.runelite.client.game.ItemManager;
import net.runelite.client.ui.ColorScheme;
import net.runelite.client.ui.FontManager;
import net.runelite.client.ui.PluginPanel;
import net.runelite.client.util.QuantityFormatter;

class LootPanel extends PluginPanel
{
	private static final int BOX_WIDTH = 42;
	private static final Color ALCH_COLOR = new Color(255, 170, 0);
	private static final Color SELL_COLOR = new Color(110, 200, 110);

	private final ItemManager itemManager;
	private final ClientThread clientThread;
	private final JPanel list = new JPanel();
	private final Map<SentinelLoot, JLabel> hints = new EnumMap<>(SentinelLoot.class);
	private final JLabel shardCount = new JLabel("-");

	LootPanel(ItemManager itemManager, ClientThread clientThread, Set<Integer> highlighted, Set<Integer> withSound,
		BiConsumer<Integer, Boolean> onHighlight, BiConsumer<Integer, Boolean> onSound, Runnable onPreview,
		Runnable onEditCount)
	{
		this.itemManager = itemManager;
		this.clientThread = clientThread;
		setLayout(new BorderLayout(0, 8));
		setBorder(new EmptyBorder(10, 10, 10, 10));

		JPanel top = new JPanel();
		top.setLayout(new BoxLayout(top, BoxLayout.Y_AXIS));

		JPanel counter = new JPanel(new BorderLayout(6, 0));
		counter.setBackground(ColorScheme.DARKER_GRAY_COLOR);
		counter.setBorder(new EmptyBorder(6, 6, 6, 6));
		counter.setAlignmentX(LEFT_ALIGNMENT);
		counter.setMaximumSize(new Dimension(Integer.MAX_VALUE, 48));
		JLabel shardIcon = new JLabel();
		shardIcon.setPreferredSize(new Dimension(36, 32));
		itemManager.getImage(ItemID.BLOOD_SHARD).addTo(shardIcon);
		counter.add(shardIcon, BorderLayout.WEST);
		JPanel counterText = new JPanel(new GridLayout(2, 1));
		counterText.setOpaque(false);
		JLabel counterTitle = new JLabel("Blood shards obtained");
		counterTitle.setFont(FontManager.getRunescapeSmallFont());
		counterTitle.setForeground(ColorScheme.LIGHT_GRAY_COLOR);
		shardCount.setFont(FontManager.getRunescapeBoldFont());
		shardCount.setForeground(new Color(220, 40, 40));
		counterText.add(counterTitle);
		counterText.add(shardCount);
		counter.add(counterText, BorderLayout.CENTER);
		JButton edit = new JButton("Edit");
		edit.setFocusPainted(false);
		edit.setToolTipText("Set the count yourself");
		edit.addActionListener(e -> onEditCount.run());
		counter.add(edit, BorderLayout.EAST);
		top.add(counter);
		JLabel syncHint = new JLabel("<html>Tip: open your collection log at Other &gt; Slayer to sync this.</html>");
		syncHint.setFont(FontManager.getRunescapeSmallFont());
		syncHint.setForeground(ColorScheme.LIGHT_GRAY_COLOR);
		syncHint.setBorder(new EmptyBorder(4, 0, 0, 0));
		top.add(syncHint);
		top.add(javax.swing.Box.createVerticalStrut(10));

		JLabel title = new JLabel("Sentinel loot");
		title.setFont(FontManager.getRunescapeBoldFont());
		title.setForeground(Color.WHITE);
		top.add(title);

		JLabel help = new JLabel("<html>Tick what to highlight on the floor, and which drops should play a sound.</html>");
		help.setForeground(ColorScheme.LIGHT_GRAY_COLOR);
		help.setBorder(new EmptyBorder(4, 0, 8, 0));
		top.add(help);

		JButton preview = new JButton("Preview loot sound");
		preview.setFocusPainted(false);
		preview.addActionListener(e -> onPreview.run());
		preview.setAlignmentX(LEFT_ALIGNMENT);
		top.add(preview);

		JPanel header = row();
		header.setBackground(ColorScheme.DARK_GRAY_COLOR);
		JLabel itemHeader = new JLabel("Item");
		itemHeader.setForeground(ColorScheme.LIGHT_GRAY_COLOR);
		header.add(itemHeader, BorderLayout.CENTER);
		header.add(boxes(headerLabel("Show"), headerLabel("Sound")), BorderLayout.EAST);
		header.setBorder(new EmptyBorder(10, 4, 4, 0));

		JPanel north = new JPanel(new BorderLayout());
		north.add(top, BorderLayout.CENTER);
		north.add(header, BorderLayout.SOUTH);
		add(north, BorderLayout.NORTH);

		list.setLayout(new GridLayout(0, 1, 0, 2));
		for (SentinelLoot loot : SentinelLoot.values())
		{
			list.add(itemRow(loot, highlighted.contains(loot.getItemId()), withSound.contains(loot.getItemId()), onHighlight, onSound));
		}
		add(list, BorderLayout.CENTER);
	}

	private JPanel itemRow(SentinelLoot loot, boolean highlight, boolean sound,
		BiConsumer<Integer, Boolean> onHighlight, BiConsumer<Integer, Boolean> onSound)
	{
		JPanel row = row();
		row.setBackground(ColorScheme.DARKER_GRAY_COLOR);
		row.setBorder(new EmptyBorder(2, 2, 2, 0));

		JLabel icon = new JLabel();
		icon.setPreferredSize(new Dimension(36, 32));
		icon.setHorizontalAlignment(SwingConstants.CENTER);
		itemManager.getImage(loot.getItemId(), loot.getAvgQuantity(), loot.getAvgQuantity() > 1).addTo(icon);
		row.add(icon, BorderLayout.WEST);

		JPanel text = new JPanel(new GridLayout(2, 1));
		text.setOpaque(false);
		text.setBorder(new EmptyBorder(0, 4, 0, 0));
		JLabel name = new JLabel(loot.getName());
		name.setForeground(Color.WHITE);
		name.setFont(FontManager.getRunescapeSmallFont());
		JLabel hint = new JLabel(loot.isAlch() ? "Alch" : "Sell");
		hint.setFont(FontManager.getRunescapeSmallFont());
		hint.setForeground(loot.isAlch() ? ALCH_COLOR : SELL_COLOR);
		text.add(name);
		text.add(hint);
		hints.put(loot, hint);
		row.add(text, BorderLayout.CENTER);

		JCheckBox show = checkbox(highlight, "Highlight " + loot.getName() + " on the floor");
		show.addActionListener(e -> onHighlight.accept(loot.getItemId(), show.isSelected()));
		JCheckBox ding = checkbox(sound, "Play a sound when " + loot.getName() + " drops");
		ding.addActionListener(e -> onSound.accept(loot.getItemId(), ding.isSelected()));
		row.add(boxes(show, ding), BorderLayout.EAST);

		row.setToolTipText(loot.getName() + (loot.isAlch() ? ": high alch it" : ": sell it on the GE"));
		return row;
	}

	// null when logged out, since the count is saved per account
	void setShardCount(Integer count)
	{
		SwingUtilities.invokeLater(() -> shardCount.setText(count == null ? "Log in to see" : String.valueOf(count)));
	}

	// Prices come from RuneLite's own price cache (no extra web requests). They load in the
	// background after startup and must be read on the client thread, so refresh on open.
	@Override
	public void onActivate()
	{
		clientThread.invoke(() ->
		{
			Map<SentinelLoot, String> text = new EnumMap<>(SentinelLoot.class);
			for (SentinelLoot loot : SentinelLoot.values())
			{
				long price = (long) itemManager.getItemPrice(loot.getItemId()) * loot.getAvgQuantity();
				String action = loot.isAlch() ? "Alch" : "Sell";
				text.put(loot, price > 0 ? action + " · ~" + QuantityFormatter.quantityToStackSize(price) : action);
			}
			SwingUtilities.invokeLater(() -> text.forEach((loot, t) -> hints.get(loot).setText(t)));
		});
	}

	private static JPanel row()
	{
		return new JPanel(new BorderLayout());
	}

	private static JPanel boxes(java.awt.Component a, java.awt.Component b)
	{
		JPanel p = new JPanel(new GridLayout(1, 2));
		p.setOpaque(false);
		p.setPreferredSize(new Dimension(BOX_WIDTH * 2, 32));
		p.add(a);
		p.add(b);
		return p;
	}

	private static JCheckBox checkbox(boolean selected, String tooltip)
	{
		JCheckBox box = new JCheckBox();
		box.setSelected(selected);
		box.setOpaque(false);
		box.setHorizontalAlignment(SwingConstants.CENTER);
		box.setToolTipText(tooltip);
		box.setBorder(BorderFactory.createEmptyBorder());
		return box;
	}

	private static JLabel headerLabel(String text)
	{
		JLabel label = new JLabel(text, SwingConstants.CENTER);
		label.setForeground(ColorScheme.LIGHT_GRAY_COLOR);
		label.setFont(FontManager.getRunescapeSmallFont());
		return label;
	}
}
