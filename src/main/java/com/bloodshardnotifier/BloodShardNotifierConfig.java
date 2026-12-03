package com.bloodshardnotifier;

import net.runelite.client.config.Config;
import net.runelite.client.config.ConfigGroup;
import net.runelite.client.config.ConfigItem;
import net.runelite.client.config.Notification;
import net.runelite.client.config.Range;
import net.runelite.client.config.Units;

@ConfigGroup(BloodShardNotifierConfig.GROUP)
public interface BloodShardNotifierConfig extends Config
{
	String GROUP = "bloodshardnotifier";

	@ConfigItem(
		keyName = "notification",
		name = "Notification",
		description = "Desktop notification sent when a blood shard drops (see 'Desktop notify every' for repeats)",
		position = 0
	)
	default Notification notification()
	{
		return Notification.ON;
	}

	@Range(min = 1, max = 60)
	@Units(Units.SECONDS)
	@ConfigItem(
		keyName = "repeatSeconds",
		name = "Repeat every",
		description = "How often to repeat the in-game sound while the shard is still on the ground",
		position = 1
	)
	default int repeatSeconds()
	{
		return 3;
	}

	@Range(max = 600)
	@Units(Units.SECONDS)
	@ConfigItem(
		keyName = "desktopRepeatSeconds",
		name = "Desktop notify every",
		description = "How often to repeat the Windows notification while the shard is on the ground (0 = only once, when it drops)",
		position = 2
	)
	default int desktopRepeatSeconds()
	{
		return 30;
	}

	@ConfigItem(
		keyName = "alertSound",
		name = "Sound",
		description = "Loud alarm: the plugin's own alarm, set by 'Alarm volume' and not affected by your game volume. In-game ding: uses your game's sound effect volume.",
		position = 3
	)
	default AlertSound alertSound()
	{
		return AlertSound.ALARM;
	}

	@Range(min = 1, max = 100)
	@Units(Units.PERCENT)
	@ConfigItem(
		keyName = "alarmVolume",
		name = "Alarm volume",
		description = "Volume of the loud alarm",
		position = 4
	)
	default int alarmVolume()
	{
		return 100;
	}

	@ConfigItem(
		keyName = "flashScreen",
		name = "Flash screen",
		description = "Flash a red border and banner on the game screen until the shard is picked up",
		position = 5
	)
	default boolean flashScreen()
	{
		return true;
	}

	@ConfigItem(
		keyName = "highlightTile",
		name = "Highlight tile",
		description = "Highlight the tile the blood shard is on",
		position = 6
	)
	default boolean highlightTile()
	{
		return true;
	}

	@ConfigItem(
		keyName = "ignoreOthers",
		name = "Ignore other players' drops",
		description = "Don't alert for blood shards that belong to other players",
		position = 7
	)
	default boolean ignoreOthers()
	{
		return false;
	}

	@ConfigItem(
		keyName = "notifyInventory",
		name = "Alert on pickpocket",
		description = "Send one alert when a blood shard goes straight into your inventory (e.g. pickpocketing vyres)",
		position = 8
	)
	default boolean notifyInventory()
	{
		return true;
	}

	@Range(max = 60)
	@Units(Units.MINUTES)
	@ConfigItem(
		keyName = "giveUpMinutes",
		name = "Give up after",
		description = "Stop alerting after this long even if it wasn't picked up (0 = never give up)",
		position = 9
	)
	default int giveUpMinutes()
	{
		return 10;
	}

	@ConfigItem(
		keyName = "testItemId",
		name = "Test item ID",
		description = "For testing: treat this item like a blood shard. Drop it to trigger the alert, pick it up to stop it. Set to 0 to turn off.",
		position = 10
	)
	default int testItemId()
	{
		return 0;
	}
}
