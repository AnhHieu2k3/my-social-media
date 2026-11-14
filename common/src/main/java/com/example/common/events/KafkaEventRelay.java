package com.example.common.events;

import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.transaction.event.TransactionalEventListener;

import tools.jackson.databind.ObjectMapper;

/**
 * Sends {@link DomainEvent}s to Kafka after the publishing transaction commits, so consumers
 * never see events for data that was rolled back. Outside a transaction, events are sent at once.
 */
public class KafkaEventRelay {

	private final KafkaTemplate<String, String> kafka;

	private final ObjectMapper json;

	public KafkaEventRelay(KafkaTemplate<String, String> kafka, ObjectMapper json) {
		this.kafka = kafka;
		this.json = json;
	}

	@TransactionalEventListener(fallbackExecution = true)
	public void relay(DomainEvent event) {
		this.kafka.send(event.topic(), event.key(), this.json.writeValueAsString(event));
	}

}
