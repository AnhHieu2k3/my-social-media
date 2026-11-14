package com.user.userservice.user;

import java.time.Instant;

/** Public profile. {@code followedByMe} is relative to the user making the request. */
public record UserResponse(long id, String username, String displayName, String bio, String avatarUrl,
		Instant createdAt, long followers, long following, boolean followedByMe) {
}
