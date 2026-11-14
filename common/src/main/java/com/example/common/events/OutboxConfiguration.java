package com.example.common.events;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.util.Assert;

import tools.jackson.databind.ObjectMapper;

/**
 * Transactional outbox for services that publish events. Enable it with {@code app.outbox.enabled=true}
 * and {@code app.outbox.table=<schema>.outbox}; the table comes from the service's Flyway migration.
 */
@Configuration(proxyBeanMethods = false)
@ConditionalOnProperty(name = "app.outbox.enabled", havingValue = "true")
@EnableScheduling
public class OutboxConfiguration {

	private final String table;

	OutboxConfiguration(@Value("${app.outbox.table}") String table) {
		Assert.isTrue(table.matches("[a-z_]+\\.[a-z_]+"), "app.outbox.table must look like schema.table");
		this.table = table;
	}

	@Bean
	OutboxWriter outboxWriter(JdbcTemplate jdbc, ObjectMapper json) {
		return new OutboxWriter(jdbc, json, this.table);
	}

	@Bean
	OutboxRelay outboxRelay(JdbcTemplate jdbc, KafkaTemplate<String, String> kafka,
			PlatformTransactionManager transactionManager) {
		return new OutboxRelay(jdbc, kafka, new TransactionTemplate(transactionManager), this.table);
	}

}
