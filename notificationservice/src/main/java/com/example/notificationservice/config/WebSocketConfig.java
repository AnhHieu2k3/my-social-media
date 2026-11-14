package com.example.notificationservice.config;

import java.security.Principal;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.config.ChannelRegistration;
import org.springframework.messaging.simp.config.MessageBrokerRegistry;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.web.socket.config.annotation.EnableWebSocketMessageBroker;
import org.springframework.web.socket.config.annotation.StompEndpointRegistry;
import org.springframework.web.socket.config.annotation.WebSocketMessageBrokerConfigurer;

/**
 * STOMP over WebSocket at {@code /ws}. Clients send {@code Authorization: Bearer <token>} as a
 * CONNECT header, then subscribe to {@code /user/queue/notifications} and {@code /user/queue/messages}.
 */
@Configuration
@EnableWebSocketMessageBroker
class WebSocketConfig implements WebSocketMessageBrokerConfigurer {

	private final JwtDecoder jwtDecoder;

	private final String[] allowedOrigins;

	WebSocketConfig(JwtDecoder jwtDecoder, @Value("${app.websocket.allowed-origins}") String[] allowedOrigins) {
		this.jwtDecoder = jwtDecoder;
		this.allowedOrigins = allowedOrigins;
	}

	@Override
	public void registerStompEndpoints(StompEndpointRegistry registry) {
		registry.addEndpoint("/ws").setAllowedOriginPatterns(this.allowedOrigins);
	}

	@Override
	public void configureMessageBroker(MessageBrokerRegistry registry) {
		registry.enableSimpleBroker("/queue");
		registry.setApplicationDestinationPrefixes("/app");
		registry.setUserDestinationPrefix("/user");
	}

	@Override
	public void configureClientInboundChannel(ChannelRegistration registration) {
		registration.interceptors(new ChannelInterceptor() {
			@Override
			public Message<?> preSend(Message<?> message, MessageChannel channel) {
				StompHeaderAccessor accessor = MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);
				if (accessor == null) {
					return message;
				}
				if (StompCommand.CONNECT.equals(accessor.getCommand())) {
					accessor.setUser(authenticate(accessor.getFirstNativeHeader("Authorization")));
				}
				else if (accessor.getUser() == null) {
					throw new IllegalStateException("Not connected");
				}
				return message;
			}
		});
	}

	/** The principal name is the user id, so convertAndSendToUser(userId, ...) reaches that user. */
	private Principal authenticate(String header) {
		if (header == null || !header.startsWith("Bearer ")) {
			throw new IllegalArgumentException("Missing bearer token");
		}
		try {
			String userId = this.jwtDecoder.decode(header.substring(7)).getSubject();
			return () -> userId;
		}
		catch (JwtException ex) {
			throw new IllegalArgumentException("Invalid token", ex);
		}
	}

}
