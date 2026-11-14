package com.example.common;

import com.example.common.events.EventReader;
import com.example.common.events.OutboxConfiguration;
import com.example.common.events.Topics;
import com.example.common.web.ApiExceptionHandler;
import org.apache.kafka.clients.admin.NewTopic;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.core.KafkaAdmin;

import tools.jackson.databind.ObjectMapper;

/** Registers the shared beans in every service that depends on the common module. */
@AutoConfiguration
@Import({ ApiExceptionHandler.class, OutboxConfiguration.class })
public class CommonAutoConfiguration {

	@Bean
	EventReader eventReader(ObjectMapper json) {
		return new EventReader(json);
	}

	/** Creates all event topics on startup (no-op when they exist). Replication uses the broker default. */
	@Bean
	KafkaAdmin.NewTopics socialTopics() {
		return new KafkaAdmin.NewTopics(Topics.ALL.stream()
			.map(name -> TopicBuilder.name(name).partitions(3).build())
			.toArray(NewTopic[]::new));
	}

}
