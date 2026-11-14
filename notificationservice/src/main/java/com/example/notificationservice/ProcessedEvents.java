package com.example.notificationservice;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

import com.example.common.events.OutboxRelay;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.common.header.Header;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Remembers which events were handled, so an event Kafka delivers twice creates only one notification.
 * Call {@link #firstTime} in the same transaction as the handler's writes.
 */
@Component
class ProcessedEvents {

	private final JdbcTemplate jdbc;

	ProcessedEvents(JdbcTemplate jdbc) {
		this.jdbc = jdbc;
	}

	/**
	 * Records the event as processed. Returns false if it already was. Events without an id (sent before
	 * the outbox existed) are always processed.
	 */
	@Transactional(propagation = Propagation.MANDATORY)
	boolean firstTime(ConsumerRecord<?, ?> record) {
		Header header = record.headers().lastHeader(OutboxRelay.EVENT_ID_HEADER);
		if (header == null) {
			return true;
		}
		UUID eventId = UUID.fromString(new String(header.value(), StandardCharsets.UTF_8));
		return this.jdbc.update("insert into notify.processed_events (event_id) values (?) on conflict do nothing",
				eventId) == 1;
	}

	/** Redelivery happens within minutes; a month of history is plenty. */
	@Scheduled(cron = "0 23 3 * * *")
	void cleanup() {
		this.jdbc.update("delete from notify.processed_events where processed_at < now() - interval '30 days'");
	}

}
