package com.example.gateway;

import reactor.core.publisher.Mono;

import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.security.core.context.ReactiveSecurityContextHolder;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;

/**
 * Passes the signed-in user's id to services in {@code X-User-Id} (handy for logs and tracing).
 * Any client-supplied value is removed first so it cannot be spoofed.
 */
@Component
class UserIdHeaderFilter implements GlobalFilter, Ordered {

	static final String HEADER = "X-User-Id";

	@Override
	public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
		return ReactiveSecurityContextHolder.getContext()
			.map(SecurityContext::getAuthentication)
			.filter(JwtAuthenticationToken.class::isInstance)
			.map(auth -> ((JwtAuthenticationToken) auth).getToken().getSubject())
			.defaultIfEmpty("")
			.flatMap(userId -> chain.filter(exchange.mutate().request(r -> r.headers(h -> {
				h.remove(HEADER);
				if (!userId.isEmpty()) {
					h.set(HEADER, userId);
				}
			})).build()));
	}

	@Override
	public int getOrder() {
		return Ordered.HIGHEST_PRECEDENCE;
	}

}
