package com.example.common.security;

import org.springframework.security.oauth2.jwt.Jwt;

/** Reads the signed-in user from the access token. The token subject is the user id. */
public final class CurrentUser {

	public static final String USERNAME_CLAIM = "username";

	public static long id(Jwt jwt) {
		return Long.parseLong(jwt.getSubject());
	}

	public static String username(Jwt jwt) {
		return jwt.getClaimAsString(USERNAME_CLAIM);
	}

	private CurrentUser() {
	}

}
