package com.user.userservice.auth;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * @param privateKeyLocation PKCS#8 PEM file with the RSA signing key; blank = generate one at startup
 * @param publicKeyLocation X.509 PEM file with the matching public key
 * @param cookiePath path of the refresh-token cookie as the browser sees it (behind the gateway)
 */
@ConfigurationProperties("app.auth")
public record AuthProperties(String issuer, Duration accessTokenTtl, Duration refreshTokenTtl,
		String privateKeyLocation, String publicKeyLocation, String cookiePath, boolean cookieSecure) {
}
