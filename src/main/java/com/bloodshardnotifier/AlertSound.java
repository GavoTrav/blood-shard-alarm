package com.bloodshardnotifier;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum AlertSound
{
	ALARM("Loud alarm"),
	GAME("In-game ding"),
	OFF("Off");

	private final String name;

	@Override
	public String toString()
	{
		return name;
	}
}
