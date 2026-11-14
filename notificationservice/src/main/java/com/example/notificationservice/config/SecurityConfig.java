package com.example.notificationservice.config;

import com.example.common.security.ServiceSecurity;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
public class SecurityConfig {

	// The WebSocket handshake is public; the access token is checked on STOMP CONNECT (WebSocketConfig).
	@Bean
	SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
		return ServiceSecurity.jwtResourceServer(http, "/ws", "/ws/**");
	}

}
