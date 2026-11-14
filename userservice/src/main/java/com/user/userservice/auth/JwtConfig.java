package com.user.userservice.auth;

import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.X509EncodedKeySpec;
import java.util.Base64;

import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.source.ImmutableJWKSet;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.util.StringUtils;

/** RSA key used to sign access tokens. Other services verify tokens via /.well-known/jwks.json. */
@Configuration
class JwtConfig {

	private static final Logger log = LoggerFactory.getLogger(JwtConfig.class);

	@Bean
	RSAKey signingKey(AuthProperties props) throws Exception {
		KeyPair pair;
		if (StringUtils.hasText(props.privateKeyLocation()) && StringUtils.hasText(props.publicKeyLocation())) {
			KeyFactory rsa = KeyFactory.getInstance("RSA");
			pair = new KeyPair(rsa.generatePublic(new X509EncodedKeySpec(pem(props.publicKeyLocation()))),
					rsa.generatePrivate(new PKCS8EncodedKeySpec(pem(props.privateKeyLocation()))));
		}
		else {
			log.warn("No JWT key files configured; generating a temporary key. Tokens become invalid on restart.");
			KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
			generator.initialize(2048);
			pair = generator.generateKeyPair();
		}
		RSAKey key = new RSAKey.Builder((RSAPublicKey) pair.getPublic()).privateKey((RSAPrivateKey) pair.getPrivate())
			.keyIDFromThumbprint()
			.build();
		return key;
	}

	@Bean
	JWKSet jwkSet(RSAKey signingKey) {
		return new JWKSet(signingKey);
	}

	@Bean
	JwtEncoder jwtEncoder(JWKSet jwkSet) {
		return new NimbusJwtEncoder(new ImmutableJWKSet<>(jwkSet));
	}

	@Bean
	JwtDecoder jwtDecoder(RSAKey signingKey) throws Exception {
		return NimbusJwtDecoder.withPublicKey(signingKey.toRSAPublicKey()).build();
	}

	private static byte[] pem(String location) throws Exception {
		String text = Files.readString(Path.of(location)).replaceAll("-----[A-Z ]+-----", "").replaceAll("\\s", "");
		return Base64.getDecoder().decode(text);
	}

}
