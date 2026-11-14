package com.user.userservice.auth;

import com.example.common.web.Errors;
import com.user.userservice.user.User;
import com.user.userservice.user.UserResponse;
import com.user.userservice.user.UserService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Register / login / refresh / logout. The access token is returned in the body; the refresh
 * token travels only in an httpOnly cookie so page scripts can never read it.
 */
@RestController
@RequestMapping("/auth")
class AuthController {

	static final String REFRESH_COOKIE = "refresh_token";

	private final UserService users;

	private final TokenService tokens;

	private final AuthProperties props;

	AuthController(UserService users, TokenService tokens, AuthProperties props) {
		this.users = users;
		this.tokens = tokens;
		this.props = props;
	}

	record RegisterRequest(
			@NotBlank @Size(min = 3, max = 30) @Pattern(regexp = "[A-Za-z0-9_]+",
					message = "may contain only letters, digits and underscores") String username,
			@NotBlank @Email @Size(max = 254) String email,
			@NotBlank @Size(min = 8, max = 72) String password,
			@Size(max = 50) String displayName) {
	}

	/** {@code login} is a username or an email address. */
	record LoginRequest(@NotBlank String login, @NotBlank String password) {
	}

	record AuthResponse(String accessToken, String tokenType, long expiresIn, UserResponse user) {
	}

	@PostMapping("/register")
	ResponseEntity<AuthResponse> register(@Valid @RequestBody RegisterRequest req) {
		User user = this.users.register(req.username(), req.email(), req.password(), req.displayName());
		return signedIn(HttpStatus.CREATED, user);
	}

	@PostMapping("/login")
	ResponseEntity<AuthResponse> login(@Valid @RequestBody LoginRequest req) {
		User user = this.users.authenticate(req.login(), req.password())
			.orElseThrow(() -> Errors.unauthorized("Wrong username/email or password"));
		return signedIn(HttpStatus.OK, user);
	}

	@PostMapping("/refresh")
	ResponseEntity<AuthResponse> refresh(@CookieValue(name = REFRESH_COOKIE, required = false) String refreshToken) {
		if (refreshToken == null) {
			throw Errors.unauthorized("No refresh token");
		}
		User user = this.tokens.consumeRefreshToken(refreshToken)
			.flatMap(this.users::findById)
			.orElseThrow(() -> Errors.unauthorized("Refresh token expired or revoked"));
		return signedIn(HttpStatus.OK, user);
	}

	@PostMapping("/logout")
	ResponseEntity<Void> logout(@CookieValue(name = REFRESH_COOKIE, required = false) String refreshToken) {
		if (refreshToken != null) {
			this.tokens.revokeRefreshToken(refreshToken);
		}
		return ResponseEntity.noContent().header(HttpHeaders.SET_COOKIE, cookie("", 0).toString()).build();
	}

	private ResponseEntity<AuthResponse> signedIn(HttpStatus status, User user) {
		String refreshToken = this.tokens.newRefreshToken(user.getId());
		AuthResponse body = new AuthResponse(this.tokens.accessToken(user), "Bearer",
				this.props.accessTokenTtl().toSeconds(), this.users.toResponse(user, user.getId()));
		return ResponseEntity.status(status)
			.header(HttpHeaders.SET_COOKIE,
					cookie(refreshToken, this.props.refreshTokenTtl().toSeconds()).toString())
			.body(body);
	}

	private ResponseCookie cookie(String value, long maxAgeSeconds) {
		return ResponseCookie.from(REFRESH_COOKIE, value)
			.httpOnly(true)
			.secure(this.props.cookieSecure())
			.sameSite("Strict")
			.path(this.props.cookiePath())
			.maxAge(maxAgeSeconds)
			.build();
	}

}
