package com.bloodshardalarm;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum AlertSound
{
	CHIME("Soft chime", "chime.wav"),
	BELL("Bell", "bell.wav"),
	PING("Gentle ping", "ping.wav"),
	HEARTBEAT("Heartbeat", "heartbeat.wav"),
	ALARM("Loud alarm", "alarm.wav"),
	GAME("In-game ding", null),
	CUSTOM("Custom sound file", null),
	OFF("Off", null);

	private final String name;
	private final String file;

	@Override
	public String toString()
	{
		return name;
	}
}
