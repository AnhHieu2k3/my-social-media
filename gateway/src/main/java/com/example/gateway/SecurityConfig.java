package com.example.gateway;

import java.net.InetSocketAddress;
import java.util.Optional;

import reactor.core.publisher.Mono;

import org.springframework.cloud.gateway.filter.ratelimit.KeyResolver;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.web.server.ServerHttpSecurity;
import org.springframework.security.web.server.SecurityWebFilterChain;

/**
 * First line of defence: rejects requests without a valid access token before they reach a
 * service. Services verify the token again, so a request that bypasses the gateway is still checked.
 */
@Configuration
class SecurityConfig {

	@Bean
	SecurityWebFilterChain securityWebFilterChain(ServerHttpSecurity http) {
		return http
			.csrf(ServerHttpSecurity.CsrfSpec::disable)
			.httpBasic(ServerHttpSecurity.HttpBasicSpec::disable)
			.formLogin(ServerHttpSecurity.FormLoginSpec::disable)
			.authorizeExchange(auth -> auth
				.pathMatchers(HttpMethod.OPTIONS).permitAll()
				.pathMatchers("/actuator/health", "/actuator/health/**", "/actuator/info").permitAll()
				.pathMatchers("/api/auth/**").permitAll()
				// Browsers cannot send headers on a WebSocket handshake; the token is checked on STOMP CONNECT.
				.pathMatchers("/ws", "/ws/**").permitAll()
				.anyExchange().authenticated())
			.oauth2ResourceServer(oauth -> oauth.jwt(Customizer.withDefaults()))
			.build();
	}

	/** Rate-limit key: the client's IP address. */
	@Bean
	KeyResolver clientIpKeyResolver() {
		return exchange -> Mono.just(Optional.ofNullable(exchange.getRequest().getRemoteAddress())
			.map(InetSocketAddress::getAddress)
			.map(a -> a.getHostAddress())
			.orElse("unknown"));
	}

}
