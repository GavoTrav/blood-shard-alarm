package com.bloodshardnotifier;

import com.google.inject.Provides;
import java.time.Duration;
import java.time.Instant;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ScheduledExecutorService;
import javax.inject.Inject;
import lombok.extern.slf4j.Slf4j;
import net.runelite.api.ChatMessageType;
import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.ItemContainer;
import net.runelite.api.Tile;
import net.runelite.api.TileItem;
import net.runelite.api.WorldView;
import net.runelite.api.coords.LocalPoint;
import net.runelite.api.coords.WorldPoint;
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
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginDescriptor;
import net.runelite.client.ui.overlay.OverlayManager;

@Slf4j
@PluginDescriptor(
	name = "Blood Shard Notifier",
	description = "Keeps notifying you when a blood shard drops until you pick it up",
	tags = {"blood", "shard", "vyre", "vyrewatch", "darkmeyer", "drop", "notify", "loot"}
)
public class BloodShardNotifierPlugin extends Plugin
{
	private static final String NAG = "Blood shard on the ground! Pick it up!";

	@Inject
	private Client client;

	@Inject
	private ClientThread clientThread;

	@Inject
	private Notifier notifier;

	@Inject
	private AudioPlayer audioPlayer;

	@Inject
	private ScheduledExecutorService executor;

	@Inject
	private ChatMessageManager chatMessageManager;

	@Inject
	private OverlayManager overlayManager;

	@Inject
	private BloodShardNotifierOverlay overlay;

	@Inject
	private BloodShardNotifierConfig config;

	private final Map<WorldPoint, Instant> shardTiles = new HashMap<>();
	// checked next tick, after the inventory updates
	private final Set<WorldPoint> pendingChecks = new HashSet<>();

	private Instant lastAlert = Instant.EPOCH;
	private Instant lastDesktopAlert = Instant.EPOCH;
	private int lastInventoryCount = -1;
	private boolean sceneReloaded;

	@Override
	protected void startUp()
	{
		overlayManager.add(overlay);
		clientThread.invoke(() ->
		{
			if (client.getGameState() == GameState.LOGGED_IN)
			{
				lastInventoryCount = inventoryShardCount();
				scanScene();
			}
		});
	}

	@Override
	protected void shutDown()
	{
		overlayManager.remove(overlay);
		reset();
	}

	private void reset()
	{
		shardTiles.clear();
		pendingChecks.clear();
		lastInventoryCount = -1;
		lastAlert = Instant.EPOCH;
		lastDesktopAlert = Instant.EPOCH;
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
		TileItem item = event.getItem();
		if (!isTrackable(item))
		{
			return;
		}

		WorldPoint wp = event.getTile().getWorldLocation();
		pendingChecks.remove(wp);
		boolean wasAlerting = isAlerting();
		if (shardTiles.putIfAbsent(wp, Instant.now()) == null && !wasAlerting)
		{
			chat("A blood shard has dropped! You'll be reminded until you pick it up.");
			lastDesktopAlert = Instant.EPOCH;
			alert();
		}
	}

	@Subscribe
	public void onItemDespawned(ItemDespawned event)
	{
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

		if (previous < 0 || count <= previous)
		{
			return;
		}

		if (!shardTiles.isEmpty())
		{
			pendingChecks.addAll(shardTiles.keySet());
			resolvePending(true);
		}
		else if (config.notifyInventory() && !isBankOpen())
		{
			chat("You got a blood shard!");
			notifier.notify(config.notification(), "You got a blood shard!");
			playSound();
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
			// recheck shards that may have despawned while we were away
			pendingChecks.addAll(shardTiles.keySet());
		}

		resolvePending(false);

		if (shardTiles.isEmpty())
		{
			return;
		}

		int giveUp = config.giveUpMinutes();
		if (giveUp > 0)
		{
			Instant cutoff = Instant.now().minus(Duration.ofMinutes(giveUp));
			if (shardTiles.values().removeIf(seen -> seen.isBefore(cutoff)) && shardTiles.isEmpty())
			{
				chat("Gave up reminding you about the blood shard.");
				return;
			}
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
		playSound();

		int desktopRepeat = config.desktopRepeatSeconds();
		boolean first = lastDesktopAlert.equals(Instant.EPOCH);
		if (first || (desktopRepeat > 0 && Duration.between(lastDesktopAlert, now).getSeconds() >= desktopRepeat))
		{
			lastDesktopAlert = now;
			notifier.notify(config.notification(), NAG);
		}
	}

	private void playSound()
	{
		switch (config.alertSound())
		{
			case GAME:
				client.playSoundEffect(SoundEffectID.GE_TRADE_OK);
				break;
			case ALARM:
				float gain = (float) (20 * Math.log10(config.alarmVolume() / 100.0));
				executor.submit(() ->
				{
					try
					{
						audioPlayer.play(BloodShardNotifierPlugin.class, "alarm.wav", gain);
					}
					catch (Exception e)
					{
						log.warn("Couldn't play blood shard alarm", e);
					}
				});
				break;
			default:
				break;
		}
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
		int test = config.testItemId();
		return container.count(ItemID.BLOOD_SHARD) + (test > 0 && test != ItemID.BLOOD_SHARD ? container.count(test) : 0);
	}

	private boolean isShardId(int id)
	{
		return id == ItemID.BLOOD_SHARD || (config.testItemId() > 0 && id == config.testItemId());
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
	BloodShardNotifierConfig provideConfig(ConfigManager configManager)
	{
		return configManager.getConfig(BloodShardNotifierConfig.class);
	}
}
