package com.example.common.events;

/**
 * An event for other services. Publish it with Spring's {@code ApplicationEventPublisher} inside a
 * {@code @Transactional} method: {@link OutboxWriter} stores it with the data change and
 * {@link OutboxRelay} sends it to Kafka after the commit.
 */
public interface DomainEvent {

	String topic();

	/** Kafka record key; events with the same key keep their order. */
	String key();

}
