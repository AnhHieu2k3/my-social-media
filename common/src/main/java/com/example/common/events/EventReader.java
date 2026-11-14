package com.example.common.events;

import tools.jackson.databind.ObjectMapper;

/** Parses the JSON payload of a Kafka record into its event record. */
public class EventReader {

	private final ObjectMapper json;

	public EventReader(ObjectMapper json) {
		this.json = json;
	}

	public <T> T read(String payload, Class<T> type) {
		return this.json.readValue(payload, type);
	}

}
