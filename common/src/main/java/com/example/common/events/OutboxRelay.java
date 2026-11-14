package com.example.common.events;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import org.apache.kafka.clients.producer.ProducerRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Sends unsent outbox rows to Kafka, oldest first, and marks them as sent. If Kafka is unavailable the
 * rows stay and are retried on the next run, so an event is delivered at least once; consumers use the
 * {@value #EVENT_ID_HEADER} header to ignore repeats.
 * <p>
 * A Postgres advisory lock lets only one replica relay at a time, which keeps events in order.
 */
public class OutboxRelay {

	/** Kafka header carrying the event's unique id (UTF-8 UUID string). */
	public static final String EVENT_ID_HEADER = "event-id";

	private static final Logger log = LoggerFactory.getLogger(OutboxRelay.class);

	private static final int BATCH_SIZE = 100;

	private static final Duration SEND_TIMEOUT = Duration.ofSeconds(20);

	private final JdbcTemplate jdbc;

	private final KafkaTemplate<String, String> kafka;

	private final TransactionTemplate tx;

	private final String table;

	private boolean failing;

	public OutboxRelay(JdbcTemplate jdbc, KafkaTemplate<String, String> kafka, TransactionTemplate tx, String table) {
		this.jdbc = jdbc;
		this.kafka = kafka;
		this.tx = tx;
		this.table = table;
	}

	private record Row(UUID id, String topic, String key, String payload) {
	}

	@Scheduled(fixedDelayString = "${app.outbox.poll-interval:500ms}")
	public void relay() {
		while (Boolean.TRUE.equals(this.tx.execute(status -> relayBatch()))) {
			// a full batch was sent; there may be more
		}
	}

	/** @return true when a full batch was sent, so another run should follow right away */
	boolean relayBatch() {
		Boolean locked = this.jdbc.queryForObject("select pg_try_advisory_xact_lock(hashtext(?))", Boolean.class,
				this.table);
		if (!Boolean.TRUE.equals(locked)) {
			return false; // another replica is relaying
		}
		List<Row> rows = this.jdbc.query(
				"select id, topic, key, payload::text from " + this.table
						+ " where sent_at is null order by seq limit " + BATCH_SIZE,
				(rs, i) -> new Row(rs.getObject(1, UUID.class), rs.getString(2), rs.getString(3), rs.getString(4)));
		if (rows.isEmpty()) {
			return false;
		}
		try {
			CompletableFuture<?>[] sends = rows.stream().map(this::send).toArray(CompletableFuture[]::new);
			CompletableFuture.allOf(sends).get(SEND_TIMEOUT.toMillis(), TimeUnit.MILLISECONDS);
		}
		catch (Exception ex) {
			if (!this.failing) {
				log.warn("Kafka unavailable, {} outbox event(s) will be retried: {}", rows.size(), ex.toString());
				this.failing = true;
			}
			return false;
		}
		if (this.failing) {
			log.info("Kafka reachable again, outbox relay resumed");
			this.failing = false;
		}
		this.jdbc.batchUpdate("update " + this.table + " set sent_at = now() where id = ?",
				rows.stream().map(r -> new Object[] { r.id() }).toList());
		return rows.size() == BATCH_SIZE;
	}

	private CompletableFuture<?> send(Row row) {
		ProducerRecord<String, String> record = new ProducerRecord<>(row.topic(), row.key(), row.payload());
		record.headers().add(EVENT_ID_HEADER, row.id().toString().getBytes(StandardCharsets.UTF_8));
		return this.kafka.send(record);
	}

	/** Sent rows are kept for a week to help debugging, then removed. */
	@Scheduled(cron = "${app.outbox.cleanup-cron:0 17 * * * *}")
	public void cleanup() {
		int deleted = this.jdbc.update("delete from " + this.table + " where sent_at < now() - interval '7 days'");
		if (deleted > 0) {
			log.debug("Removed {} sent outbox rows", deleted);
		}
	}

}
