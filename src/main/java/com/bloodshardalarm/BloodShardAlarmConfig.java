package com.bloodshardalarm;

import java.awt.Color;
import net.runelite.client.config.Alpha;
import net.runelite.client.config.Config;
import net.runelite.client.config.ConfigGroup;
import net.runelite.client.config.ConfigItem;
import net.runelite.client.config.ConfigSection;
import net.runelite.client.config.Notification;
import net.runelite.client.config.Range;
import net.runelite.client.config.Units;

@ConfigGroup(BloodShardAlarmConfig.GROUP)
public interface BloodShardAlarmConfig extends Config
{
	String GROUP = "bloodshardalarm";

	@ConfigSection(name = "Blood shard", description = "Alerts for blood shard drops", position = 0)
	String shardSection = "shard";

	@ConfigSection(name = "Low hitpoints", description = "Play a sound when your hitpoints get low", position = 1)
	String hpSection = "lowHp";

	@ConfigSection(name = "Low prayer", description = "Play a sound when your prayer points get low", position = 2)
	String prayerSection = "lowPrayer";

	@ConfigSection(name = "Sentinel loot", description = "Highlight Vyrewatch Sentinel drops. Pick which ones in the Blood Shard Alarm sidebar panel.", position = 3)
	String lootSection = "loot";

	@ConfigItem(
		keyName = "vyreAreasOnly",
		name = "Only in Darkmeyer",
		description = "Only run the alarms, low HP/prayer sounds and loot highlights in Darkmeyer, where the vyres are. Untick to use them anywhere.",
		position = -1
	)
	default boolean vyreAreasOnly()
	{
		return true;
	}

	@ConfigItem(
		keyName = "notification",
		name = "Notification",
		description = "Desktop notification sent when a blood shard drops (see 'Desktop notify every' for repeats)",
		position = 0,
		section = shardSection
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
		position = 1,
		section = shardSection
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
		position = 2,
		section = shardSection
	)
	default int desktopRepeatSeconds()
	{
		return 30;
	}

	@ConfigItem(
		keyName = "alertSound",
		name = "Sound",
		description = "Sound to play. In-game ding uses your game's volume, the rest use the Volume setting below. Custom sound file is a .wav you pick with 'Choose custom sound'.",
		position = 3,
		section = shardSection
	)
	default AlertSound alertSound()
	{
		return AlertSound.BELL;
	}

	@Range(min = 1, max = 100)
	@Units(Units.PERCENT)
	@ConfigItem(
		keyName = "alarmVolume",
		name = "Volume",
		description = "Volume of the blood shard sound (not affected by your game volume)",
		position = 4,
		section = shardSection
	)
	default int alarmVolume()
	{
		return 100;
	}

	String PREVIEW_SOUND_KEY = "previewSound";

	@ConfigItem(
		keyName = PREVIEW_SOUND_KEY,
		name = "Preview sound",
		description = "Tick this to hear the selected sound at the current volume",
		position = 5,
		section = shardSection
	)
	default boolean previewSound()
	{
		return false;
	}

	String CHOOSE_SOUND_KEY = "chooseCustomSound";

	@ConfigItem(
		keyName = CHOOSE_SOUND_KEY,
		name = "Choose custom sound...",
		description = "Tick this to pick a .wav file from your PC. It's copied into the plugin's folder and the Sound option is set to 'Custom sound file'.",
		position = 6,
		section = shardSection
	)
	default boolean chooseCustomSound()
	{
		return false;
	}

	@ConfigItem(
		keyName = "flashScreen",
		name = "Flash screen",
		description = "Flash a red border and banner on the game screen until the shard is picked up",
		position = 7,
		section = shardSection
	)
	default boolean flashScreen()
	{
		return true;
	}

	@ConfigItem(
		keyName = "highlightTile",
		name = "Highlight tile",
		description = "Highlight the tile the blood shard is on",
		position = 8,
		section = shardSection
	)
	default boolean highlightTile()
	{
		return true;
	}

	@ConfigItem(
		keyName = "ignoreOthers",
		name = "Ignore other players' drops",
		description = "Don't alert for blood shards that belong to other players",
		position = 9,
		section = shardSection
	)
	default boolean ignoreOthers()
	{
		return false;
	}

	@ConfigItem(
		keyName = "notifyInventory",
		name = "Alert on pickpocket",
		description = "Send one alert when a blood shard goes straight into your inventory (e.g. pickpocketing vyres)",
		position = 10,
		section = shardSection
	)
	default boolean notifyInventory()
	{
		return true;
	}

	@ConfigItem(
		keyName = "lowHpEnabled",
		name = "Enable",
		description = "Play a sound when your hitpoints drop to or below the threshold",
		position = 0,
		section = hpSection
	)
	default boolean lowHpEnabled()
	{
		return false;
	}

	@Range(min = 1, max = 99)
	@ConfigItem(
		keyName = "lowHpThreshold",
		name = "Threshold",
		description = "Alert when your hitpoints are at or below this",
		position = 1,
		section = hpSection
	)
	default int lowHpThreshold()
	{
		return 20;
	}

	@ConfigItem(
		keyName = "lowHpSound",
		name = "Sound",
		description = "Sound to play when your hitpoints are low",
		position = 2,
		section = hpSection
	)
	default AlertSound lowHpSound()
	{
		return AlertSound.HEARTBEAT;
	}

	@Range(min = 1, max = 100)
	@Units(Units.PERCENT)
	@ConfigItem(
		keyName = "lowHpVolume",
		name = "Volume",
		description = "Volume of the low hitpoints sound (not affected by your game volume)",
		position = 3,
		section = hpSection
	)
	default int lowHpVolume()
	{
		return 70;
	}

	String PREVIEW_HP_KEY = "previewHpSound";

	@ConfigItem(
		keyName = PREVIEW_HP_KEY,
		name = "Preview sound",
		description = "Tick this to hear the selected sound at the current volume",
		position = 4,
		section = hpSection
	)
	default boolean previewHpSound()
	{
		return false;
	}

	String CHOOSE_HP_KEY = "chooseHpSound";

	@ConfigItem(
		keyName = CHOOSE_HP_KEY,
		name = "Choose custom sound...",
		description = "Tick this to pick a .wav file from your PC for the low hitpoints sound",
		position = 5,
		section = hpSection
	)
	default boolean chooseHpSound()
	{
		return false;
	}

	@Range(max = 120)
	@Units(Units.SECONDS)
	@ConfigItem(
		keyName = "lowHpRepeatSeconds",
		name = "Repeat every",
		description = "Keep playing the sound this often while your hitpoints stay low (0 = once each time they drop)",
		position = 6,
		section = hpSection
	)
	default int lowHpRepeatSeconds()
	{
		return 0;
	}

	@ConfigItem(
		keyName = "lowHpNotification",
		name = "Notification",
		description = "Desktop notification when your hitpoints get low",
		position = 7,
		section = hpSection
	)
	default Notification lowHpNotification()
	{
		return Notification.OFF;
	}

	@ConfigItem(
		keyName = "lowPrayerEnabled",
		name = "Enable",
		description = "Play a sound when your prayer points drop to or below the threshold",
		position = 0,
		section = prayerSection
	)
	default boolean lowPrayerEnabled()
	{
		return false;
	}

	@Range(min = 1, max = 99)
	@ConfigItem(
		keyName = "lowPrayerThreshold",
		name = "Threshold",
		description = "Alert when your prayer points are at or below this",
		position = 1,
		section = prayerSection
	)
	default int lowPrayerThreshold()
	{
		return 10;
	}

	@ConfigItem(
		keyName = "lowPrayerSound",
		name = "Sound",
		description = "Sound to play when your prayer points are low",
		position = 2,
		section = prayerSection
	)
	default AlertSound lowPrayerSound()
	{
		return AlertSound.CHIME;
	}

	@Range(min = 1, max = 100)
	@Units(Units.PERCENT)
	@ConfigItem(
		keyName = "lowPrayerVolume",
		name = "Volume",
		description = "Volume of the low prayer sound (not affected by your game volume)",
		position = 3,
		section = prayerSection
	)
	default int lowPrayerVolume()
	{
		return 70;
	}

	String PREVIEW_PRAYER_KEY = "previewPrayerSound";

	@ConfigItem(
		keyName = PREVIEW_PRAYER_KEY,
		name = "Preview sound",
		description = "Tick this to hear the selected sound at the current volume",
		position = 4,
		section = prayerSection
	)
	default boolean previewPrayerSound()
	{
		return false;
	}

	String CHOOSE_PRAYER_KEY = "choosePrayerSound";

	@ConfigItem(
		keyName = CHOOSE_PRAYER_KEY,
		name = "Choose custom sound...",
		description = "Tick this to pick a .wav file from your PC for the low prayer sound",
		position = 5,
		section = prayerSection
	)
	default boolean choosePrayerSound()
	{
		return false;
	}

	@Range(max = 120)
	@Units(Units.SECONDS)
	@ConfigItem(
		keyName = "lowPrayerRepeatSeconds",
		name = "Repeat every",
		description = "Keep playing the sound this often while your prayer points stay low (0 = once each time they drop)",
		position = 6,
		section = prayerSection
	)
	default int lowPrayerRepeatSeconds()
	{
		return 0;
	}

	@ConfigItem(
		keyName = "lowPrayerNotification",
		name = "Notification",
		description = "Desktop notification when your prayer points get low",
		position = 7,
		section = prayerSection
	)
	default Notification lowPrayerNotification()
	{
		return Notification.OFF;
	}

	@ConfigItem(
		keyName = "highlightLoot",
		name = "Highlight loot",
		description = "Highlight the drops ticked in the sidebar panel",
		position = 0,
		section = lootSection
	)
	default boolean highlightLoot()
	{
		return true;
	}

	@Alpha
	@ConfigItem(
		keyName = "lootColor",
		name = "Highlight colour",
		description = "Colour used to highlight loot on the floor",
		position = 1,
		section = lootSection
	)
	default Color lootColor()
	{
		return new Color(255, 170, 0);
	}

	@ConfigItem(
		keyName = "showLootPanel",
		name = "Show sidebar panel",
		description = "Show the loot list in the RuneLite sidebar",
		position = 2,
		section = lootSection
	)
	default boolean showLootPanel()
	{
		return true;
	}

	@ConfigItem(
		keyName = "lootSound",
		name = "Sound",
		description = "Sound to play when a drop with the sound box ticked lands",
		position = 3,
		section = lootSection
	)
	default AlertSound lootSound()
	{
		return AlertSound.PING;
	}

	@Range(min = 1, max = 100)
	@Units(Units.PERCENT)
	@ConfigItem(
		keyName = "lootVolume",
		name = "Volume",
		description = "Volume of the loot sound (not affected by your game volume)",
		position = 4,
		section = lootSection
	)
	default int lootVolume()
	{
		return 70;
	}

	String PREVIEW_LOOT_KEY = "previewLootSound";

	@ConfigItem(
		keyName = PREVIEW_LOOT_KEY,
		name = "Preview sound",
		description = "Tick this to hear the selected sound at the current volume",
		position = 5,
		section = lootSection
	)
	default boolean previewLootSound()
	{
		return false;
	}

	String CHOOSE_LOOT_KEY = "chooseLootSound";

	@ConfigItem(
		keyName = CHOOSE_LOOT_KEY,
		name = "Choose custom sound...",
		description = "Tick this to pick a .wav file from your PC for the loot sound",
		position = 6,
		section = lootSection
	)
	default boolean chooseLootSound()
	{
		return false;
	}

	String LOOT_HIGHLIGHT_KEY = "lootHighlightIds";

	@ConfigItem(
		keyName = LOOT_HIGHLIGHT_KEY,
		name = "",
		description = "",
		hidden = true
	)
	default String lootHighlightIds()
	{
		return SentinelLoot.DEFAULT_HIGHLIGHTS;
	}

	String LOOT_SOUND_IDS_KEY = "lootSoundIds";

	@ConfigItem(
		keyName = LOOT_SOUND_IDS_KEY,
		name = "",
		description = "",
		hidden = true
	)
	default String lootSoundIds()
	{
		return "";
	}
}
