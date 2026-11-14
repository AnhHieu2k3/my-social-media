package com.user.userservice.user;

import java.util.List;

import com.example.common.security.CurrentUser;
import com.example.common.web.CursorPage;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/users")
class UserController {

	private static final int PAGE_SIZE = 20;

	private final UserService users;

	UserController(UserService users) {
		this.users = users;
	}

	/** Fields left null are unchanged; an empty string clears bio/avatar. */
	record UpdateProfileRequest(@Size(max = 50) String displayName, @Size(max = 300) String bio,
			@Size(max = 500) String avatarUrl) {
	}

	@GetMapping("/me")
	UserResponse me(@AuthenticationPrincipal Jwt jwt) {
		long me = CurrentUser.id(jwt);
		return this.users.get(me, me);
	}

	@PatchMapping("/me")
	UserResponse updateMe(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody UpdateProfileRequest req) {
		return this.users.updateProfile(CurrentUser.id(jwt), req.displayName(), req.bio(), req.avatarUrl());
	}

	@GetMapping("/search")
	List<UserResponse> search(@AuthenticationPrincipal Jwt jwt, @RequestParam String q) {
		return this.users.search(q, PAGE_SIZE, CurrentUser.id(jwt));
	}

	@GetMapping("/id/{id}")
	UserResponse byId(@AuthenticationPrincipal Jwt jwt, @PathVariable long id) {
		return this.users.get(id, CurrentUser.id(jwt));
	}

	@GetMapping("/{username}")
	UserResponse byUsername(@AuthenticationPrincipal Jwt jwt, @PathVariable String username) {
		return this.users.getByUsername(username, CurrentUser.id(jwt));
	}

	@PostMapping("/{id}/follow")
	ResponseEntity<Void> follow(@AuthenticationPrincipal Jwt jwt, @PathVariable long id) {
		this.users.follow(CurrentUser.id(jwt), id);
		return ResponseEntity.noContent().build();
	}

	@DeleteMapping("/{id}/follow")
	ResponseEntity<Void> unfollow(@AuthenticationPrincipal Jwt jwt, @PathVariable long id) {
		this.users.unfollow(CurrentUser.id(jwt), id);
		return ResponseEntity.noContent().build();
	}

	@GetMapping("/{id}/followers")
	CursorPage<UserResponse> followers(@AuthenticationPrincipal Jwt jwt, @PathVariable long id,
			@RequestParam(required = false) String cursor) {
		return this.users.followers(id, cursor, PAGE_SIZE, CurrentUser.id(jwt));
	}

	@GetMapping("/{id}/following")
	CursorPage<UserResponse> following(@AuthenticationPrincipal Jwt jwt, @PathVariable long id,
			@RequestParam(required = false) String cursor) {
		return this.users.following(id, cursor, PAGE_SIZE, CurrentUser.id(jwt));
	}

}
