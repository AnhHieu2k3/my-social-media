package com.user.userservice.auth;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.Optional;

import com.example.common.security.CurrentUser;
import com.user.userservice.user.User;

import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;

/**
 * Issues short-lived JWT access tokens and long-lived opaque refresh tokens. Refresh tokens are
 * stored in Redis (hashed) and are single-use: every refresh returns a new one.
 */
@Service
public class TokenService {

	private static final String REFRESH_PREFIX = "refresh:";

	private final JwtEncoder encoder;

	private final StringRedisTemplate redis;

	private final AuthProperties props;

	private final SecureRandom random = new SecureRandom();

	TokenService(JwtEncoder encoder, StringRedisTemplate redis, AuthProperties props) {
		this.encoder = encoder;
		this.redis = redis;
		this.props = props;
	}

	public String accessToken(User user) {
		Instant now = Instant.now();
		JwtClaimsSet claims = JwtClaimsSet.builder()
			.issuer(this.props.issuer())
			.subject(String.valueOf(user.getId()))
			.claim(CurrentUser.USERNAME_CLAIM, user.getUsername())
			.issuedAt(now)
			.expiresAt(now.plus(this.props.accessTokenTtl()))
			.build();
		JwsHeader header = JwsHeader.with(SignatureAlgorithm.RS256).build();
		return this.encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
	}

	public String newRefreshToken(long userId) {
		byte[] bytes = new byte[32];
		this.random.nextBytes(bytes);
		String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
		this.redis.opsForValue().set(key(token), String.valueOf(userId), this.props.refreshTokenTtl());
		return token;
	}

	/** Consumes a refresh token and returns its user id, if the token was valid. */
	public Optional<Long> consumeRefreshToken(String token) {
		return Optional.ofNullable(this.redis.opsForValue().getAndDelete(key(token))).map(Long::valueOf);
	}

	public void revokeRefreshToken(String token) {
		this.redis.delete(key(token));
	}

	private static String key(String token) {
		try {
			byte[] hash = MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8));
			return REFRESH_PREFIX + Base64.getUrlEncoder().withoutPadding().encodeToString(hash);
		}
		catch (NoSuchAlgorithmException ex) {
			throw new IllegalStateException(ex);
		}
	}

}
