package com.user.userservice;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import org.junit.jupiter.api.Test;
import org.testcontainers.junit.jupiter.Testcontainers;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;

import static org.assertj.core.api.Assertions.assertThat;

/** Full auth + follow flow against real Postgres, Kafka and Redis (needs Docker). */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(TestcontainersConfiguration.class)
@Testcontainers(disabledWithoutDocker = true)
class UserserviceApplicationTests {

	@LocalServerPort
	int port;

	@Autowired
	ObjectMapper json;

	final HttpClient http = HttpClient.newHttpClient();

	@Test
	void registerLoginFollowAndRefresh() throws Exception {
		HttpResponse<String> alice = post("/auth/register",
				"{\"username\":\"alice\",\"email\":\"alice@example.com\",\"password\":\"password123\"}", null, null);
		assertThat(alice.statusCode()).isEqualTo(201);
		long aliceId = read(alice).get("user").get("id").asLong();

		HttpResponse<String> bob = post("/auth/register",
				"{\"username\":\"bob\",\"email\":\"bob@example.com\",\"password\":\"password123\"}", null, null);
		long bobId = read(bob).get("user").get("id").asLong();

		// Same username in another case is rejected
		assertThat(post("/auth/register",
				"{\"username\":\"ALICE\",\"email\":\"a2@example.com\",\"password\":\"password123\"}", null, null)
			.statusCode()).isEqualTo(409);

		assertThat(post("/auth/login", "{\"login\":\"alice\",\"password\":\"wrong-password\"}", null, null)
			.statusCode()).isEqualTo(401);
		HttpResponse<String> login = post("/auth/login",
				"{\"login\":\"alice@example.com\",\"password\":\"password123\"}", null, null);
		assertThat(login.statusCode()).isEqualTo(200);
		String token = read(login).get("accessToken").asString();

		assertThat(get("/users/me", null).statusCode()).isEqualTo(401);
		assertThat(read(get("/users/me", token)).get("username").asString()).isEqualTo("alice");

		assertThat(post("/users/" + bobId + "/follow", "", token, null).statusCode()).isEqualTo(204);
		JsonNode bobProfile = read(get("/users/bob", token));
		assertThat(bobProfile.get("followers").asLong()).isEqualTo(1);
		assertThat(bobProfile.get("followedByMe").asBoolean()).isTrue();
		JsonNode followers = read(get("/users/" + bobId + "/followers", token));
		assertThat(followers.get("items").get(0).get("id").asLong()).isEqualTo(aliceId);

		// Refresh tokens are single-use
		String cookie = login.headers().firstValue("Set-Cookie").orElseThrow().split(";")[0];
		assertThat(post("/auth/refresh", "", null, cookie).statusCode()).isEqualTo(200);
		assertThat(post("/auth/refresh", "", null, cookie).statusCode()).isEqualTo(401);

		assertThat(get("/.well-known/jwks.json", null).body()).contains("\"kty\":\"RSA\"");
	}

	private HttpResponse<String> post(String path, String body, String token, String cookie) throws Exception {
		HttpRequest.Builder req = HttpRequest.newBuilder(uri(path))
			.header("Content-Type", "application/json")
			.POST(HttpRequest.BodyPublishers.ofString(body));
		if (token != null) {
			req.header("Authorization", "Bearer " + token);
		}
		if (cookie != null) {
			req.header("Cookie", cookie);
		}
		return this.http.send(req.build(), HttpResponse.BodyHandlers.ofString());
	}

	private HttpResponse<String> get(String path, String token) throws Exception {
		HttpRequest.Builder req = HttpRequest.newBuilder(uri(path)).GET();
		if (token != null) {
			req.header("Authorization", "Bearer " + token);
		}
		return this.http.send(req.build(), HttpResponse.BodyHandlers.ofString());
	}

	private JsonNode read(HttpResponse<String> response) {
		return this.json.readTree(response.body());
	}

	private URI uri(String path) {
		return URI.create("http://localhost:" + this.port + path);
	}

}
