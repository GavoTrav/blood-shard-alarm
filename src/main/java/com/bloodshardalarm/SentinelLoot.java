package com.bloodshardalarm;

import java.util.Arrays;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import net.runelite.api.gameval.ItemID;

// Vyrewatch Sentinel drops. avgQuantity is used to show roughly what one drop is worth.
@Getter
@RequiredArgsConstructor
enum SentinelLoot
{
	RUNE_KITESHIELD("Rune kiteshield", ItemID.RUNE_KITESHIELD, 1, true, true),
	RUNE_FULL_HELM("Rune full helm", ItemID.RUNE_FULL_HELM, 1, true, true),
	ADAMANT_PLATEBODY("Adamant platebody", ItemID.ADAMANT_PLATEBODY, 1, true, true),
	RUNE_DAGGER("Rune dagger", ItemID.RUNE_DAGGER, 1, true, true),
	ADAMANT_PLATELEGS("Adamant platelegs", ItemID.ADAMANT_PLATELEGS, 1, true, true),
	ONYX_BOLT_TIPS("Onyx bolt tips", ItemID.XBOWS_BOLT_TIPS_ONYX, 10, false, true),
	RUNITE_BAR("Runite bar", ItemID.RUNITE_BAR, 1, false, true),
	RUNITE_ORE("Runite ore", ItemID.RUNITE_ORE, 1, false, true),
	BLOOD_RUNE("Blood rune", ItemID.BLOODRUNE, 12, false, true),
	DRAGONSTONE_BOLT_TIPS("Dragonstone bolt tips", ItemID.XBOWS_BOLT_TIPS_DRAGONSTONE, 10, false, true),
	DEATH_RUNE("Death rune", ItemID.DEATHRUNE, 8, false, true),
	DIAMOND_BOLT_TIPS("Diamond bolt tips", ItemID.XBOWS_BOLT_TIPS_DIAMOND, 10, false, true),
	NATURE_RUNE("Nature rune", ItemID.NATURERUNE, 8, false, true),
	COAL("Coal", ItemID.COAL, 8, false, true),
	RUNE_JAVELIN("Rune javelin", ItemID.RUNE_JAVELIN, 10, false, true),
	VAMPYRE_DUST("Vampyre dust", ItemID.VAMPIRE_DUST, 1, false, true),
	RUBY_BOLT_TIPS("Ruby bolt tips", ItemID.XBOWS_BOLT_TIPS_RUBY, 10, false, false),
	TOPAZ_BOLT_TIPS("Topaz bolt tips", ItemID.XBOWS_BOLT_TIPS_REDTOPAZ, 10, false, false),
	YEW_LOGS("Yew logs", ItemID.YEW_LOGS, 6, false, false),
	EMERALD_BOLT_TIPS("Emerald bolt tips", ItemID.XBOWS_BOLT_TIPS_EMERALD, 10, false, false),
	RUNE_ARROW("Rune arrow", ItemID.RUNE_ARROW, 7, false, false),
	BARK("Bark", ItemID.HOLLOW_BARK, 6, false, false),
	OPAL_BOLT_TIPS("Opal bolt tips", ItemID.OPAL_BOLTTIPS, 10, false, false),
	JADE_BOLT_TIPS("Jade bolt tips", ItemID.XBOWS_BOLT_TIPS_JADE, 10, false, false),
	PEARL_BOLT_TIPS("Pearl bolt tips", ItemID.PEARL_BOLTTIPS, 10, false, false),
	SAPPHIRE_BOLT_TIPS("Sapphire bolt tips", ItemID.XBOWS_BOLT_TIPS_SAPPHIRE, 10, false, false);

	private final String name;
	private final int itemId;
	private final int avgQuantity;
	// true if high alching beats selling it on the GE
	private final boolean alch;
	private final boolean highlightByDefault;

	static final String DEFAULT_HIGHLIGHTS = Arrays.stream(values())
		.filter(SentinelLoot::isHighlightByDefault)
		.map(l -> String.valueOf(l.getItemId()))
		.collect(Collectors.joining(","));

	private static final Map<Integer, SentinelLoot> BY_ID = Arrays.stream(values())
		.collect(Collectors.toMap(SentinelLoot::getItemId, Function.identity()));

	static SentinelLoot byId(int itemId)
	{
		return BY_ID.get(itemId);
	}

	static boolean contains(int itemId)
	{
		return BY_ID.containsKey(itemId);
	}
}
