package com.example.common.events;

import java.util.UUID;

import org.springframework.context.event.EventListener;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import tools.jackson.databind.ObjectMapper;

/**
 * Stores each published {@link DomainEvent} in the outbox table, inside the publishing transaction.
 * The event is saved if and only if the data change is, and {@link OutboxRelay} sends it to Kafka later.
 */
public class OutboxWriter {

	private final JdbcTemplate jdbc;

	private final ObjectMapper json;

	private final String insertSql;

	public OutboxWriter(JdbcTemplate jdbc, ObjectMapper json, String table) {
		this.jdbc = jdbc;
		this.json = json;
		this.insertSql = "insert into " + table + " (id, topic, key, payload) values (?, ?, ?, cast(? as jsonb))";
	}

	@EventListener
	public void write(DomainEvent event) {
		if (!TransactionSynchronizationManager.isActualTransactionActive()) {
			throw new IllegalStateException(
					"Publish " + event.getClass().getSimpleName() + " inside a @Transactional method");
		}
		this.jdbc.update(this.insertSql, UUID.randomUUID(), event.topic(), event.key(),
				this.json.writeValueAsString(event));
	}

}
