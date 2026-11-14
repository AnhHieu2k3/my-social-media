package com.example.notificationservice;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

import com.example.common.events.OutboxRelay;
import com.example.common.events.Topics;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.junit.jupiter.api.Test;
import org.testcontainers.junit.jupiter.Testcontainers;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;

@SpringBootTest
@Import(TestcontainersConfiguration.class)
@Testcontainers(disabledWithoutDocker = true)
class NotificationserviceApplicationTests {

	@Autowired
	EventListeners listeners;

	@Autowired
	JdbcTemplate jdbc;

	@Test
	void contextLoads() {
	}

	@Test
	void redeliveredEventCreatesOneNotification() {
		long followee = 800_001;
		ConsumerRecord<String, String> record = followed(800_002, followee, UUID.randomUUID());

		this.listeners.userFollowed(record);
		this.listeners.userFollowed(record);

		assertThat(notificationsFor(followee)).isEqualTo(1);
	}

	@Test
	void distinctEventsEachCreateANotification() {
		long followee = 800_003;
		this.listeners.userFollowed(followed(800_004, followee, UUID.randomUUID()));
		this.listeners.userFollowed(followed(800_004, followee, UUID.randomUUID()));

		assertThat(notificationsFor(followee)).isEqualTo(2);
	}

	private static ConsumerRecord<String, String> followed(long follower, long followee, UUID eventId) {
		String payload = "{\"followerId\":" + follower + ",\"followeeId\":" + followee + "}";
		ConsumerRecord<String, String> record = new ConsumerRecord<>(Topics.USER_FOLLOWED, 0, 0,
				String.valueOf(followee), payload);
		record.headers().add(OutboxRelay.EVENT_ID_HEADER, eventId.toString().getBytes(StandardCharsets.UTF_8));
		return record;
	}

	private int notificationsFor(long userId) {
		return this.jdbc.queryForObject("select count(*) from notify.notifications where user_id = ?", Integer.class,
				userId);
	}

}
