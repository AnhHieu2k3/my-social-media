package com.example.postservice;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.example.common.events.OutboxRelay;
import com.example.common.events.PostEvents.PostCreated;
import com.example.common.events.Topics;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.junit.jupiter.api.Test;
import org.testcontainers.kafka.KafkaContainer;
import org.testcontainers.junit.jupiter.Testcontainers;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionTemplate;

/** The outbox keeps events while Kafka is down and sends them once it is back. */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
@Testcontainers(disabledWithoutDocker = true)
class OutboxRelayTest {

	@Autowired
	ApplicationEventPublisher events;

	@Autowired
	TransactionTemplate tx;

	@Autowired
	JdbcTemplate jdbc;

	@Autowired
	KafkaContainer kafka;

	@Test
	void eventIsSentAfterCommitWithEventId() throws Exception {
		long authorId = 900_001;
		publish(authorId);

		List<ConsumerRecord<String, String>> received = consume(authorId, Duration.ofSeconds(20));
		assertThat(received).isNotEmpty();
		assertThat(eventIds(received)).hasSize(1);
		awaitUnsentCount(authorId, 0, Duration.ofSeconds(10));
	}

	@Test
	void rolledBackEventIsNeverStored() {
		long authorId = 900_002;
		assertThatThrownBy(() -> this.tx.executeWithoutResult(status -> {
			this.events.publishEvent(new PostCreated(1, authorId, Instant.now()));
			throw new IllegalStateException("rollback");
		})).hasMessage("rollback");
		assertThat(rows(authorId)).isZero();
	}

	@Test
	void publishingOutsideATransactionFails() {
		assertThatThrownBy(() -> this.events.publishEvent(new PostCreated(1, 900_003, Instant.now())))
			.isInstanceOf(IllegalStateException.class);
	}

	@Test
	void eventWaitsWhileKafkaIsDownAndIsSentOnceItIsBack() throws Exception {
		long authorId = 900_004;
		var docker = this.kafka.getDockerClient();
		docker.pauseContainerCmd(this.kafka.getContainerId()).exec();
		try {
			publish(authorId);
			// Several relay attempts fail during this time (send timeout is 15s)
			Thread.sleep(20_000);
			assertThat(unsent(authorId)).isEqualTo(1);
		}
		finally {
			docker.unpauseContainerCmd(this.kafka.getContainerId()).exec();
		}

		awaitUnsentCount(authorId, 0, Duration.ofSeconds(60));
		List<ConsumerRecord<String, String>> received = consume(authorId, Duration.ofSeconds(20));
		assertThat(received).isNotEmpty();
		// At-least-once: a resend is possible, but it carries the same event id so consumers skip it
		assertThat(eventIds(received)).hasSize(1);
	}

	private void publish(long authorId) {
		this.tx.executeWithoutResult(status -> this.events.publishEvent(new PostCreated(1, authorId, Instant.now())));
	}

	private int rows(long authorId) {
		return this.jdbc.queryForObject("select count(*) from posts.outbox where key = ?", Integer.class,
				String.valueOf(authorId));
	}

	private int unsent(long authorId) {
		return this.jdbc.queryForObject("select count(*) from posts.outbox where key = ? and sent_at is null",
				Integer.class, String.valueOf(authorId));
	}

	private void awaitUnsentCount(long authorId, int expected, Duration timeout) throws InterruptedException {
		Instant deadline = Instant.now().plus(timeout);
		while (unsent(authorId) != expected && Instant.now().isBefore(deadline)) {
			Thread.sleep(200);
		}
		assertThat(unsent(authorId)).isEqualTo(expected);
	}

	/** Reads the topic from the start and returns the records with this key. */
	private List<ConsumerRecord<String, String>> consume(long authorId, Duration timeout) {
		Map<String, Object> config = Map.of(ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, this.kafka.getBootstrapServers(),
				ConsumerConfig.GROUP_ID_CONFIG, "outbox-test-" + System.nanoTime(),
				ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest");
		List<ConsumerRecord<String, String>> matches = new ArrayList<>();
		try (var consumer = new KafkaConsumer<>(config, new StringDeserializer(), new StringDeserializer())) {
			consumer.subscribe(List.of(Topics.POST_CREATED));
			Instant deadline = Instant.now().plus(timeout);
			while (matches.isEmpty() && Instant.now().isBefore(deadline)) {
				consumer.poll(Duration.ofMillis(500)).forEach(r -> {
					if (String.valueOf(authorId).equals(r.key())) {
						matches.add(r);
					}
				});
			}
			// Pick up any duplicate that follows shortly after
			consumer.poll(Duration.ofSeconds(1)).forEach(r -> {
				if (String.valueOf(authorId).equals(r.key())) {
					matches.add(r);
				}
			});
		}
		return matches;
	}

	private static Set<String> eventIds(List<ConsumerRecord<String, String>> records) {
		Set<String> ids = new HashSet<>();
		for (ConsumerRecord<String, String> r : records) {
			var header = r.headers().lastHeader(OutboxRelay.EVENT_ID_HEADER);
			assertThat(header).as("event-id header").isNotNull();
			ids.add(new String(header.value(), StandardCharsets.UTF_8));
		}
		return ids;
	}

}
