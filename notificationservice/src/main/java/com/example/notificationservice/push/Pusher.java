package com.example.notificationservice.push;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.connection.MessageListener;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.listener.ChannelTopic;
import org.springframework.data.redis.listener.RedisMessageListenerContainer;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Component;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * Sends a payload to a user's open WebSocket sessions. The user may be connected to any replica,
 * so every push goes through a Redis channel that all replicas listen to; each replica delivers
 * to the sessions it holds.
 */
@Component
public class Pusher {

	static final String CHANNEL = "ws-push";

	private final StringRedisTemplate redis;

	private final ObjectMapper json;

	Pusher(StringRedisTemplate redis, ObjectMapper json) {
		this.redis = redis;
		this.json = json;
	}

	/** @param queue e.g. "/queue/notifications" */
	public void push(long userId, String queue, Object payload) {
		record Envelope(long userId, String queue, Object payload) {
		}
		this.redis.convertAndSend(CHANNEL, this.json.writeValueAsString(new Envelope(userId, queue, payload)));
	}

	@Configuration
	static class Relay {

		@Bean
		RedisMessageListenerContainer pushListener(RedisConnectionFactory redis, SimpMessagingTemplate stomp,
				ObjectMapper json) {
			MessageListener listener = (message, pattern) -> {
				JsonNode envelope = json.readTree(message.getBody());
				stomp.convertAndSendToUser(envelope.get("userId").asString(), envelope.get("queue").asString(),
						envelope.get("payload"));
			};
			RedisMessageListenerContainer container = new RedisMessageListenerContainer();
			container.setConnectionFactory(redis);
			container.addMessageListener(listener, new ChannelTopic(CHANNEL));
			return container;
		}

	}

}
