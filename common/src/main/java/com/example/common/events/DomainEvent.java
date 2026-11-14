package com.example.common.events;

/**
 * An event that is relayed to Kafka once the surrounding transaction commits.
 * Publish it with Spring's {@code ApplicationEventPublisher}; see {@link KafkaEventRelay}.
 */
public interface DomainEvent {

	String topic();

	/** Kafka record key; events with the same key keep their order. */
	String key();

}
