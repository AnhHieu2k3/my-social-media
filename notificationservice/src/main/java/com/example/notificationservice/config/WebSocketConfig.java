package com.example.notificationservice.config;

import java.security.Principal;
import java.time.Instant;
import java.util.Map;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.MessageDeliveryException;
import org.springframework.messaging.simp.config.ChannelRegistration;
import org.springframework.messaging.simp.config.MessageBrokerRegistry;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.web.socket.config.annotation.EnableWebSocketMessageBroker;
import org.springframework.web.socket.config.annotation.StompEndpointRegistry;
import org.springframework.web.socket.config.annotation.WebSocketMessageBrokerConfigurer;

/**
 * STOMP over WebSocket at {@code /ws}. Clients send {@code Authorization: Bearer <token>} as a
 * CONNECT header, then subscribe to {@code /user/queue/notifications} and {@code /user/queue/messages}.
 * <p>
 * The token is checked at CONNECT and its expiry is kept in the session: after that, SEND and SUBSCRIBE
 * frames are rejected with an ERROR frame. Clients reconnect with a fresh token before it expires.
 */
@Configuration
@EnableWebSocketMessageBroker
class WebSocketConfig implements WebSocketMessageBrokerConfigurer {

	static final String TOKEN_EXPIRES_AT = "tokenExpiresAt";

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
				StompCommand command = accessor.getCommand();
				if (StompCommand.CONNECT.equals(command)) {
					Jwt jwt = authenticate(accessor.getFirstNativeHeader("Authorization"));
					String userId = jwt.getSubject();
					Principal user = () -> userId;
					accessor.setUser(user);
					Map<String, Object> session = accessor.getSessionAttributes();
					if (session != null && jwt.getExpiresAt() != null) {
						session.put(TOKEN_EXPIRES_AT, jwt.getExpiresAt());
					}
				}
				else if (accessor.getUser() == null) {
					throw new IllegalStateException("Not connected");
				}
				else if (StompCommand.SEND.equals(command) || StompCommand.SUBSCRIBE.equals(command)) {
					Map<String, Object> session = accessor.getSessionAttributes();
					if (session != null && session.get(TOKEN_EXPIRES_AT) instanceof Instant expiresAt
							&& Instant.now().isAfter(expiresAt)) {
						throw new MessageDeliveryException("Token expired");
					}
				}
				return message;
			}
		});
	}

	/** The principal name is the token subject (user id), so convertAndSendToUser(userId, ...) reaches that user. */
	private Jwt authenticate(String header) {
		if (header == null || !header.startsWith("Bearer ")) {
			throw new IllegalArgumentException("Missing bearer token");
		}
		try {
			return this.jwtDecoder.decode(header.substring(7));
		}
		catch (JwtException ex) {
			throw new IllegalArgumentException("Invalid token", ex);
		}
	}

}
