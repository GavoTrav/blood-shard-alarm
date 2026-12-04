package com.bloodshardalarm;

import com.google.inject.Provides;
import java.io.IOException;
import java.nio.file.StandardCopyOption;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import javax.inject.Inject;
import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;
import lombok.extern.slf4j.Slf4j;
import net.runelite.api.ChatMessageType;
import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.ItemContainer;
import net.runelite.api.Skill;
import net.runelite.api.Tile;
import net.runelite.api.TileItem;
import net.runelite.api.WorldView;
import net.runelite.api.widgets.Widget;
import net.runelite.api.coords.LocalPoint;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.events.ChatMessage;
import net.runelite.api.events.GameStateChanged;
import net.runelite.api.events.GameTick;
import net.runelite.api.events.ItemContainerChanged;
import net.runelite.api.events.ItemDespawned;
import net.runelite.api.events.ItemSpawned;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.gameval.InventoryID;
import net.runelite.api.gameval.ItemID;
import net.runelite.api.gameval.SoundEffectID;
import net.runelite.client.Notifier;
import net.runelite.client.audio.AudioPlayer;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.chat.ChatColorType;
import net.runelite.client.chat.ChatMessageBuilder;
import net.runelite.client.chat.ChatMessageManager;
import net.runelite.client.chat.QueuedMessage;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.events.ConfigChanged;
import net.runelite.client.events.RuneScapeProfileChanged;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.game.ItemManager;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginDescriptor;
import net.runelite.client.ui.ClientToolbar;
import net.runelite.client.ui.NavigationButton;
import net.runelite.client.ui.overlay.OverlayManager;
import net.runelite.client.util.Filepath;
import net.runelite.client.util.ImageUtil;
import lombok.Value;

@Slf4j
@PluginDescriptor(
	name = "Blood Shard Alarm",
	internalName = "blood-shard-alarm",
	description = "Never leave a blood shard behind. Alarms until it's picked up, counts your shards and highlights Sentinel loot.",
	tags = {"blood", "shard", "vyre", "vyrewatch", "darkmeyer", "drop", "notify", "loot", "hitpoints", "prayer", "low", "sound"}
)
public class BloodShardAlarmPlugin extends Plugin
{
	private static final String NAG = "Blood shard on the ground! Pick it up!";

	@Inject
	private Client client;

	@Inject
	private ClientThread clientThread;

	@Inject
	private Notifier notifier;

	@Inject
	private ConfigManager configManager;

	@Inject
	private AudioPlayer audioPlayer;

	@Inject
	private ScheduledExecutorService executor;

	@Inject
	private ChatMessageManager chatMessageManager;

	@Inject
	private OverlayManager overlayManager;

	@Inject
	private BloodShardAlarmOverlay overlay;

	@Inject
	private BloodShardAlarmConfig config;

	@Inject
	private ItemManager itemManager;

	@Inject
	private ClientToolbar clientToolbar;

	@Value
	static class GroundLoot
	{
		TileItem item;
		WorldPoint location;
		int itemId;
	}

	private final List<GroundLoot> groundLoot = new ArrayList<>();
	// Darkmeyer, where vyres and Vyrewatch Sentinels drop blood shards
	private static final Set<Integer> VYRE_REGIONS = Set.of(14388, 14389, 14644, 14645);
	private Set<Integer> highlightIds = Collections.emptySet();
	private Set<Integer> soundIds = Collections.emptySet();
	private static final String SHARD_COUNT_KEY = "shardCount";

	private LootPanel lootPanel;
	private Integer shardCount;
	private final List<Integer> pendingShardCounts = new ArrayList<>();
	private int lastShardDroppedTick = -10;
	private int lastPickpocketTick = -10;
	private NavigationButton navButton;
	private boolean navShown;
	private int lastLoadTick = -10;
	private int lastLootSoundTick = -10;

	private final Map<WorldPoint, Instant> shardTiles = new HashMap<>();
	// checked next tick, after the inventory updates
	private final Set<WorldPoint> pendingChecks = new HashSet<>();

	private enum Slot
	{
		SHARD("alertSound", "custom-sound.wav", "blood shard"),
		HP("lowHpSound", "custom-hp.wav", "low hitpoints"),
		PRAYER("lowPrayerSound", "custom-prayer.wav", "low prayer"),
		LOOT("lootSound", "custom-loot.wav", "loot");

		final String soundKey;
		final String customFile;
		final String label;

		Slot(String soundKey, String customFile, String label)
		{
			this.soundKey = soundKey;
			this.customFile = customFile;
			this.label = label;
		}
	}

	private Instant lastAlert = Instant.EPOCH;
	private Instant lastDesktopAlert = Instant.EPOCH;
	private int lastInventoryCount = -1;
	private boolean sceneReloaded;
	private boolean hpLow;
	private boolean prayerLow;
	private ScheduledFuture<?> pendingPreview;
	private Instant lastHpAlert = Instant.EPOCH;
	private Instant lastPrayerAlert = Instant.EPOCH;

	@Override
	protected void startUp()
	{
		overlayManager.add(overlay);
		executor.submit(this::warmUpAudio);
		loadLootSelections();

		lootPanel = new LootPanel(itemManager, clientThread, highlightIds, soundIds,
			(id, on) -> saveSelection(BloodShardAlarmConfig.LOOT_HIGHLIGHT_KEY, highlightIds, id, on),
			(id, on) -> saveSelection(BloodShardAlarmConfig.LOOT_SOUND_IDS_KEY, soundIds, id, on),
			() -> clientThread.invoke(() -> playSound(Slot.LOOT)),
			this::promptShardCount);
		loadShardCount();
		navButton = NavigationButton.builder()
			.tooltip("Blood Shard Alarm")
			.icon(ImageUtil.loadImageResource(BloodShardAlarmPlugin.class, "panel_icon.png"))
			.priority(8)
			.panel(lootPanel)
			.build();
		updateNavButton();
		clientThread.invoke(() ->
		{
			if (client.getGameState() == GameState.LOGGED_IN)
			{
				lastInventoryCount = inventoryShardCount();
				if (inVyreArea())
				{
					scanScene();
				}
			}
		});
	}

	@Override
	protected void shutDown()
	{
		overlayManager.remove(overlay);
		clientToolbar.removeNavigation(navButton);
		navShown = false;
		groundLoot.clear();
		if (pendingPreview != null)
		{
			pendingPreview.cancel(false);
		}
		reset();
	}

	private void reset()
	{
		shardTiles.clear();
		pendingChecks.clear();
		lastInventoryCount = -1;
		lastAlert = Instant.EPOCH;
		lastDesktopAlert = Instant.EPOCH;
		hpLow = false;
		prayerLow = false;
		groundLoot.clear();
		pendingShardCounts.clear();
	}

	List<GroundLoot> getGroundLoot()
	{
		return groundLoot;
	}

	boolean isHighlighted(int itemId)
	{
		return highlightIds.contains(itemId);
	}

	private void updateNavButton()
	{
		boolean show = config.showLootPanel();
		if (show && !navShown)
		{
			clientToolbar.addNavigation(navButton);
		}
		else if (!show && navShown)
		{
			clientToolbar.removeNavigation(navButton);
		}
		navShown = show;
	}

	private void loadLootSelections()
	{
		highlightIds = parseIds(config.lootHighlightIds());
		soundIds = parseIds(config.lootSoundIds());
	}

	private static Set<Integer> parseIds(String csv)
	{
		Set<Integer> ids = ConcurrentHashMap.newKeySet();
		Arrays.stream(csv.split(","))
			.map(String::trim)
			.filter(v -> v.matches("\\d+"))
			.map(Integer::parseInt)
			.forEach(ids::add);
		return ids;
	}

	private void saveSelection(String key, Set<Integer> ids, int itemId, boolean on)
	{
		if (on)
		{
			ids.add(itemId);
		}
		else
		{
			ids.remove(itemId);
		}
		String csv = ids.stream().sorted().map(String::valueOf).collect(Collectors.joining(","));
		configManager.setConfiguration(BloodShardAlarmConfig.GROUP, key, csv);
	}

	boolean isAlerting()
	{
		return !shardTiles.isEmpty();
	}

	Set<WorldPoint> getShardTiles()
	{
		return Collections.unmodifiableSet(shardTiles.keySet());
	}

	@Subscribe
	public void onItemSpawned(ItemSpawned event)
	{
		if (!inVyreArea())
		{
			return;
		}

		TileItem item = event.getItem();
		trackLoot(event.getTile().getWorldLocation(), item);
		if (!isTrackable(item))
		{
			return;
		}

		WorldPoint wp = event.getTile().getWorldLocation();
		pendingChecks.remove(wp);
		boolean wasAlerting = isAlerting();
		boolean isNew = shardTiles.putIfAbsent(wp, Instant.now()) == null;
		if (isNew && item.getOwnership() == TileItem.OWNERSHIP_SELF && client.getTickCount() - lastLoadTick >= 2)
		{
			// decided next tick, so a shard you dropped from your own inventory isn't counted
			pendingShardCounts.add(client.getTickCount());
		}
		if (isNew && !wasAlerting)
		{
			chat("A blood shard has dropped! You'll be reminded until you pick it up.");
			lastDesktopAlert = Instant.EPOCH;
			alert();
		}
	}

	@Subscribe
	public void onItemDespawned(ItemDespawned event)
	{
		groundLoot.removeIf(l -> l.getItem() == event.getItem());
		if (!isShardId(event.getItem().getId()) || client.getGameState() != GameState.LOGGED_IN)
		{
			return;
		}

		WorldPoint wp = event.getTile().getWorldLocation();
		if (shardTiles.containsKey(wp))
		{
			pendingChecks.add(wp);
		}
	}

	@Subscribe
	public void onItemContainerChanged(ItemContainerChanged event)
	{
		if (event.getContainerId() != InventoryID.INV)
		{
			return;
		}

		int count = countShards(event.getItemContainer());
		int previous = lastInventoryCount;
		lastInventoryCount = count;

		if (previous >= 0 && count < previous)
		{
			lastShardDroppedTick = client.getTickCount();
		}

		if (previous < 0 || count <= previous)
		{
			return;
		}

		if (!shardTiles.isEmpty())
		{
			// picked up off the floor
			pendingChecks.addAll(shardTiles.keySet());
			resolvePending(true);
			return;
		}

		if (client.getTickCount() - lastPickpocketTick <= 2)
		{
			addShards(count - previous);
		}

		if (config.notifyInventory() && !isBankOpen() && inVyreArea())
		{
			chat("You got a blood shard!");
			notifier.notify(config.notification(), "You got a blood shard!");
			playSound(Slot.SHARD);
		}
	}

	@Subscribe
	public void onGameStateChanged(GameStateChanged event)
	{
		switch (event.getGameState())
		{
			case LOGIN_SCREEN:
			case HOPPING:
				reset();
				break;
			case LOADING:
				sceneReloaded = true;
				// ground items are spawned again once the new area has loaded
				groundLoot.clear();
				lastLoadTick = client.getTickCount();
				break;
			case LOGGED_IN:
				lastLoadTick = client.getTickCount();
				break;
			default:
				break;
		}
	}

	@Subscribe
	public void onGameTick(GameTick tick)
	{
		if (sceneReloaded)
		{
			sceneReloaded = false;
			// we can't see shards outside the loaded area, so stop if you've left it behind
			if (shardTiles.keySet().removeIf(wp -> shardStillOnTile(wp) == null) && shardTiles.isEmpty())
			{
				chat("You left the blood shard behind, so the alarm has stopped.");
			}
			// recheck the rest in case they despawned while the area was loading
			pendingChecks.addAll(shardTiles.keySet());
		}

		if (!inVyreArea())
		{
			groundLoot.clear();
			hpLow = false;
			prayerLow = false;
			if (!shardTiles.isEmpty())
			{
				shardTiles.clear();
				pendingChecks.clear();
				chat("You left Darkmeyer, so the alarm has stopped.");
			}
		}
		else
		{
			checkLowStats();
		}
		countPendingShards();
		syncFromCollectionLog();
		resolvePending(false);

		if (shardTiles.isEmpty())
		{
			return;
		}

		if (Duration.between(lastAlert, Instant.now()).getSeconds() >= config.repeatSeconds())
		{
			alert();
		}
	}

	private void resolvePending(boolean pickedUp)
	{
		if (pendingChecks.isEmpty())
		{
			return;
		}

		boolean removedAny = false;
		for (Iterator<WorldPoint> it = pendingChecks.iterator(); it.hasNext(); )
		{
			WorldPoint wp = it.next();
			it.remove();
			Boolean present = shardStillOnTile(wp);
			if (present != null && !present)
			{
				shardTiles.remove(wp);
				removedAny = true;
			}
		}

		if (removedAny && shardTiles.isEmpty())
		{
			chat(pickedUp ? "Blood shard picked up. Nice!" : "The blood shard is gone from the ground.");
		}
	}

	// null if the tile isn't loaded
	private Boolean shardStillOnTile(WorldPoint wp)
	{
		WorldView wv = client.getTopLevelWorldView();
		LocalPoint lp = LocalPoint.fromWorld(wv, wp);
		if (lp == null)
		{
			return null;
		}

		Tile tile = wv.getScene().getTiles()[wp.getPlane()][lp.getSceneX()][lp.getSceneY()];
		if (tile == null)
		{
			return false;
		}

		List<TileItem> items = tile.getGroundItems();
		if (items != null)
		{
			for (TileItem item : items)
			{
				if (isTrackable(item))
				{
					return true;
				}
			}
		}
		return false;
	}

	private void scanScene()
	{
		WorldView wv = client.getTopLevelWorldView();
		Tile[][] tiles = wv.getScene().getTiles()[wv.getPlane()];
		for (Tile[] column : tiles)
		{
			for (Tile tile : column)
			{
				if (tile == null || tile.getGroundItems() == null)
				{
					continue;
				}
				for (TileItem item : tile.getGroundItems())
				{
					if (isTrackable(item))
					{
						shardTiles.putIfAbsent(tile.getWorldLocation(), Instant.now());
					}
				}
			}
		}
	}

	@Subscribe
	public void onChatMessage(ChatMessage event)
	{
		if ((event.getType() == ChatMessageType.SPAM || event.getType() == ChatMessageType.GAMEMESSAGE)
			&& event.getMessage().startsWith("You pick the"))
		{
			lastPickpocketTick = client.getTickCount();
		}
	}

	@Subscribe
	public void onRuneScapeProfileChanged(RuneScapeProfileChanged event)
	{
		loadShardCount();
	}

	private void countPendingShards()
	{
		int tick = client.getTickCount();
		for (Iterator<Integer> it = pendingShardCounts.iterator(); it.hasNext(); )
		{
			int spawnTick = it.next();
			if (tick <= spawnTick)
			{
				continue;
			}
			it.remove();
			if (lastShardDroppedTick < spawnTick - 1)
			{
				addShards(1);
			}
		}
	}

	// While the collection log is open on the page with the blood shard (Other > Slayer),
	// read the number under it and use that as the count.
	private void syncFromCollectionLog()
	{
		Widget items = client.getWidget(InterfaceID.Collection.ITEMS_CONTENTS);
		if (items == null || items.isHidden() || configManager.getRSProfileKey() == null)
		{
			return;
		}

		Widget[] children = items.getDynamicChildren();
		if (children == null)
		{
			return;
		}

		for (Widget child : children)
		{
			if (child.getItemId() != ItemID.BLOOD_SHARD)
			{
				continue;
			}
			// items you haven't got yet are drawn faded
			int logged = child.getOpacity() == 0 ? child.getItemQuantity() : 0;
			if (shardCount == null || logged != shardCount)
			{
				saveShardCount(logged);
				chat("Blood shard count updated from your collection log: " + logged);
			}
			return;
		}
	}

	private void loadShardCount()
	{
		shardCount = configManager.getRSProfileKey() == null ? null
			: configManager.getRSProfileConfiguration(BloodShardAlarmConfig.GROUP, SHARD_COUNT_KEY, Integer.class);
		if (shardCount == null && configManager.getRSProfileKey() != null)
		{
			shardCount = 0;
		}
		lootPanel.setShardCount(shardCount);
	}

	private void saveShardCount(int count)
	{
		shardCount = count;
		configManager.setRSProfileConfiguration(BloodShardAlarmConfig.GROUP, SHARD_COUNT_KEY, count);
		lootPanel.setShardCount(count);
	}

	private void addShards(int amount)
	{
		if (amount <= 0 || configManager.getRSProfileKey() == null)
		{
			return;
		}
		int total = (shardCount == null ? 0 : shardCount) + amount;
		saveShardCount(total);
		chat("That's blood shard #" + total + "!");
	}

	private void promptShardCount()
	{
		if (configManager.getRSProfileKey() == null)
		{
			JOptionPane.showMessageDialog(lootPanel, "Log in first, the count is saved per account.");
			return;
		}

		String answer = JOptionPane.showInputDialog(lootPanel,
			"How many blood shards have you got?\n(Or open your collection log at Other > Slayer to sync it automatically.)",
			shardCount == null ? 0 : shardCount);
		if (answer == null)
		{
			return;
		}
		try
		{
			int value = Integer.parseInt(answer.trim());
			if (value >= 0)
			{
				saveShardCount(value);
			}
		}
		catch (NumberFormatException ignored)
		{
			JOptionPane.showMessageDialog(lootPanel, "That's not a number.");
		}
	}

	private void trackLoot(WorldPoint location, TileItem item)
	{
		// noted drops (coal, logs...) use a different id to the normal item
		int id = itemManager.canonicalize(item.getId());
		if (!SentinelLoot.contains(id))
		{
			return;
		}

		groundLoot.add(new GroundLoot(item, location, id));

		int tick = client.getTickCount();
		boolean justLoaded = tick - lastLoadTick < 2;
		if (soundIds.contains(id) && !justLoaded && tick != lastLootSoundTick
			&& item.getOwnership() != TileItem.OWNERSHIP_OTHER)
		{
			lastLootSoundTick = tick;
			playSound(Slot.LOOT);
		}
	}

	private boolean inVyreArea()
	{
		if (!config.vyreAreasOnly())
		{
			return true;
		}
		if (client.getLocalPlayer() == null)
		{
			return false;
		}
		WorldPoint wp = WorldPoint.fromLocalInstance(client, client.getLocalPlayer().getLocalLocation());
		return wp != null && VYRE_REGIONS.contains(wp.getRegionID());
	}

	private boolean isTrackable(TileItem item)
	{
		if (!isShardId(item.getId()))
		{
			return false;
		}
		return !config.ignoreOthers() || item.getOwnership() != TileItem.OWNERSHIP_OTHER;
	}

	private void alert()
	{
		Instant now = Instant.now();
		lastAlert = now;
		playSound(Slot.SHARD);

		int desktopRepeat = config.desktopRepeatSeconds();
		boolean first = lastDesktopAlert.equals(Instant.EPOCH);
		if (first || (desktopRepeat > 0 && Duration.between(lastDesktopAlert, now).getSeconds() >= desktopRepeat))
		{
			lastDesktopAlert = now;
			notifier.notify(config.notification(), NAG);
		}
	}

	private void checkLowStats()
	{
		// skills read 0 until they've loaded after login
		if (client.getRealSkillLevel(Skill.HITPOINTS) == 0)
		{
			return;
		}

		if (config.lowHpEnabled())
		{
			int hp = client.getBoostedSkillLevel(Skill.HITPOINTS);
			if (hp > 0 && hp <= config.lowHpThreshold())
			{
				if (!hpLow || repeatDue(lastHpAlert, config.lowHpRepeatSeconds()))
				{
					if (!hpLow)
					{
						notifier.notify(config.lowHpNotification(), "Your hitpoints are low: " + hp);
					}
					hpLow = true;
					lastHpAlert = Instant.now();
					playSound(Slot.HP);
				}
			}
			else
			{
				hpLow = false;
			}
		}

		if (config.lowPrayerEnabled() && client.getRealSkillLevel(Skill.PRAYER) > 0)
		{
			int prayer = client.getBoostedSkillLevel(Skill.PRAYER);
			if (prayer <= config.lowPrayerThreshold())
			{
				if (!prayerLow || repeatDue(lastPrayerAlert, config.lowPrayerRepeatSeconds()))
				{
					if (!prayerLow)
					{
						notifier.notify(config.lowPrayerNotification(), "Your prayer is low: " + prayer);
					}
					prayerLow = true;
					lastPrayerAlert = Instant.now();
					playSound(Slot.PRAYER);
				}
			}
			else
			{
				prayerLow = false;
			}
		}
	}

	private static boolean repeatDue(Instant last, int seconds)
	{
		return seconds > 0 && Duration.between(last, Instant.now()).getSeconds() >= seconds;
	}

	private AlertSound soundFor(Slot slot)
	{
		switch (slot)
		{
			case HP:
				return config.lowHpSound();
			case PRAYER:
				return config.lowPrayerSound();
			case LOOT:
				return config.lootSound();
			default:
				return config.alertSound();
		}
	}

	private int volumeFor(Slot slot)
	{
		switch (slot)
		{
			case HP:
				return config.lowHpVolume();
			case PRAYER:
				return config.lowPrayerVolume();
			case LOOT:
				return config.lootVolume();
			default:
				return config.alarmVolume();
		}
	}

	private void playSound(Slot slot)
	{
		AlertSound sound = soundFor(slot);
		switch (sound)
		{
			case OFF:
				break;
			case GAME:
				client.playSoundEffect(SoundEffectID.GE_TRADE_OK);
				break;
			default:
				playAudio(slot, sound);
				break;
		}
	}

	private void playAudio(Slot slot, AlertSound sound)
	{
		float gain = (float) (20 * Math.log10(volumeFor(slot) / 100.0));
		executor.submit(() ->
		{
			try
			{
				Filepath custom = sound == AlertSound.CUSTOM ? customSoundFile(slot) : null;
				if (custom != null && custom.exists())
				{
					audioPlayer.play(custom, gain);
				}
				else
				{
					// no custom sound picked yet, fall back to a built-in one
					String file = sound.getFile() != null ? sound.getFile() : AlertSound.CHIME.getFile();
					audioPlayer.play(BloodShardAlarmPlugin.class, file, gain);
				}
			}
			catch (Exception e)
			{
				log.warn("Couldn't play {} sound", slot.label, e);
			}
		});
	}

	private Filepath customSoundFile(Slot slot) throws IOException
	{
		return getPluginDirectory().join(slot.customFile);
	}

	@Subscribe
	public void onConfigChanged(ConfigChanged event)
	{
		if (!BloodShardAlarmConfig.GROUP.equals(event.getGroup()))
		{
			return;
		}

		switch (event.getKey())
		{
			case BloodShardAlarmConfig.LOOT_HIGHLIGHT_KEY:
			case BloodShardAlarmConfig.LOOT_SOUND_IDS_KEY:
				loadLootSelectionsKeepingPanel();
				return;
			case "showLootPanel":
				SwingUtilities.invokeLater(this::updateNavButton);
				return;
			case "lootSound":
			case "lootVolume":
				previewSoon(Slot.LOOT);
				return;
			case "alertSound":
			case "alarmVolume":
				previewSoon(Slot.SHARD);
				return;
			case "lowHpSound":
			case "lowHpVolume":
				previewSoon(Slot.HP);
				return;
			case "lowPrayerSound":
			case "lowPrayerVolume":
				previewSoon(Slot.PRAYER);
				return;
			default:
				break;
		}

		if (!"true".equals(event.getNewValue()))
		{
			return;
		}

		// these settings act as buttons: do the thing, then untick
		String key = event.getKey();
		switch (key)
		{
			case BloodShardAlarmConfig.PREVIEW_SOUND_KEY:
				untick(key);
				clientThread.invoke(() -> playSound(Slot.SHARD));
				break;
			case BloodShardAlarmConfig.PREVIEW_HP_KEY:
				untick(key);
				clientThread.invoke(() -> playSound(Slot.HP));
				break;
			case BloodShardAlarmConfig.PREVIEW_PRAYER_KEY:
				untick(key);
				clientThread.invoke(() -> playSound(Slot.PRAYER));
				break;
			case BloodShardAlarmConfig.CHOOSE_SOUND_KEY:
				untick(key);
				SwingUtilities.invokeLater(() -> chooseCustomSound(Slot.SHARD));
				break;
			case BloodShardAlarmConfig.CHOOSE_HP_KEY:
				untick(key);
				SwingUtilities.invokeLater(() -> chooseCustomSound(Slot.HP));
				break;
			case BloodShardAlarmConfig.PREVIEW_LOOT_KEY:
				untick(key);
				clientThread.invoke(() -> playSound(Slot.LOOT));
				break;
			case BloodShardAlarmConfig.CHOOSE_LOOT_KEY:
				untick(key);
				SwingUtilities.invokeLater(() -> chooseCustomSound(Slot.LOOT));
				break;
			case BloodShardAlarmConfig.CHOOSE_PRAYER_KEY:
				untick(key);
				SwingUtilities.invokeLater(() -> chooseCustomSound(Slot.PRAYER));
				break;
			default:
				break;
		}
	}

	// The first sound after the client starts can get lost while Windows opens the
	// audio device, so open it once up front with a moment of silence.
	private void warmUpAudio()
	{
		try
		{
			audioPlayer.play(BloodShardAlarmPlugin.class, "silence.wav", 0f);
		}
		catch (Exception e)
		{
			log.debug("Audio warm up failed", e);
		}
	}

	// play the sound shortly after the setting stops changing, so dragging a slider doesn't spam it
	private synchronized void previewSoon(Slot slot)
	{
		if (pendingPreview != null)
		{
			pendingPreview.cancel(false);
		}
		pendingPreview = executor.schedule(() -> clientThread.invoke(() -> playSound(slot)), 400, TimeUnit.MILLISECONDS);
	}

	// the panel edits these sets directly, so only reload them if they were changed elsewhere (e.g. a config profile switch)
	private void loadLootSelectionsKeepingPanel()
	{
		Set<Integer> h = parseIds(config.lootHighlightIds());
		Set<Integer> s = parseIds(config.lootSoundIds());
		if (!h.equals(highlightIds))
		{
			highlightIds.clear();
			highlightIds.addAll(h);
		}
		if (!s.equals(soundIds))
		{
			soundIds.clear();
			soundIds.addAll(s);
		}
	}

	private void untick(String key)
	{
		configManager.setConfiguration(BloodShardAlarmConfig.GROUP, key, false);
	}

	private void chooseCustomSound(Slot slot)
	{
		List<Filepath> picked = new Filepath.Chooser()
			.setIsOpen()
			.setAcceptsFiles()
			.setDialogTitle("Choose a " + slot.label + " sound")
			.addExtensionFilter("WAV sound (*.wav)", "wav")
			.showDialog(client);
		if (picked == null || picked.isEmpty())
		{
			return;
		}

		Filepath source = picked.get(0);
		executor.submit(() ->
		{
			try
			{
				// make sure it can actually be played before we keep it (played near silently)
				audioPlayer.play(source, -60f);
			}
			catch (IllegalArgumentException e)
			{
				// the file loaded fine, this sound device just can't go that quiet
			}
			catch (Exception e)
			{
				chat("That file can't be played. Only .wav sound files work.");
				return;
			}

			try
			{
				source.copyTo(customSoundFile(slot), StandardCopyOption.REPLACE_EXISTING);
			}
			catch (Exception e)
			{
				log.warn("Couldn't copy custom sound", e);
				chat("Couldn't save that sound file.");
				return;
			}

			configManager.setConfiguration(BloodShardAlarmConfig.GROUP, slot.soundKey, AlertSound.CUSTOM);
			chat("Custom " + slot.label + " sound set to " + source.getFileName() + ".");
			previewSoon(slot);
		});
	}

	private int inventoryShardCount()
	{
		return countShards(client.getItemContainer(InventoryID.INV));
	}

	private int countShards(ItemContainer container)
	{
		if (container == null)
		{
			return 0;
		}
		return container.count(ItemID.BLOOD_SHARD);
	}

	private boolean isShardId(int id)
	{
		return id == ItemID.BLOOD_SHARD;
	}

	private boolean isBankOpen()
	{
		return client.getWidget(InterfaceID.Bankmain.UNIVERSE) != null;
	}

	private void chat(String message)
	{
		chatMessageManager.queue(QueuedMessage.builder()
			.type(ChatMessageType.GAMEMESSAGE)
			.runeLiteFormattedMessage(new ChatMessageBuilder()
				.append(ChatColorType.HIGHLIGHT)
				.append(message)
				.build())
			.build());
	}

	@Provides
	BloodShardAlarmConfig provideConfig(ConfigManager configManager)
	{
		return configManager.getConfig(BloodShardAlarmConfig.class);
	}
}
