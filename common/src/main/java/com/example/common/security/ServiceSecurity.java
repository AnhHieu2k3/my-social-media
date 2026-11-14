package com.example.common.security;

import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;

/**
 * Standard security setup for a backend service: stateless, JWT bearer tokens, health endpoints
 * public (k8s probes), everything else authenticated unless listed in {@code publicPaths}.
 */
public final class ServiceSecurity {

	public static SecurityFilterChain jwtResourceServer(HttpSecurity http, String... publicPaths) throws Exception {
		http
			.csrf(csrf -> csrf.disable())
			.sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
			.authorizeHttpRequests(auth -> {
				auth.requestMatchers("/actuator/health", "/actuator/health/**", "/actuator/info", "/error").permitAll();
				if (publicPaths.length > 0) {
					auth.requestMatchers(publicPaths).permitAll();
				}
				auth.anyRequest().authenticated();
			})
			.oauth2ResourceServer(oauth -> oauth.jwt(Customizer.withDefaults()));
		return http.build();
	}

	private ServiceSecurity() {
	}

}
