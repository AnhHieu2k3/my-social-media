package com.user.userservice.auth;

import java.util.Map;

import com.nimbusds.jose.jwk.JWKSet;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** Publishes the public signing key so the gateway and other services can verify access tokens. */
@RestController
class JwksController {

	private final JWKSet jwkSet;

	JwksController(JWKSet jwkSet) {
		this.jwkSet = jwkSet;
	}

	@GetMapping("/.well-known/jwks.json")
	Map<String, Object> jwks() {
		return this.jwkSet.toPublicJWKSet().toJSONObject();
	}

}
