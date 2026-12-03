package com.bloodshardalarm;

import net.runelite.client.RuneLite;
import net.runelite.client.externalplugins.ExternalPluginManager;

public class BloodShardAlarmPluginTest
{
	public static void main(String[] args) throws Exception
	{
		ExternalPluginManager.loadBuiltin(BloodShardAlarmPlugin.class);
		RuneLite.main(args);
	}
}
