package com.example.common.events;

import java.time.Instant;

/**
 * Events published by userservice.
 * <p>
 * Each topic is ordered only within itself, so a consumer can see {@code user.unfollowed} before the
 * {@code user.followed} it undoes, or {@code user.registered} after a {@code user.updated}. The timestamps
 * ({@code updatedAt}, {@code at}) let consumers keep the newest state and ignore older events. They are
 * null in events written before they were added.
 */
public final class UserEvents {

	public record UserRegistered(long userId, String username, String displayName, String avatarUrl,
			Instant updatedAt) implements DomainEvent {
		public String topic() { return Topics.USER_REGISTERED; }
		public String key() { return String.valueOf(userId); }
	}

	public record UserUpdated(long userId, String username, String displayName, String avatarUrl,
			Instant updatedAt) implements DomainEvent {
		public String topic() { return Topics.USER_UPDATED; }
		public String key() { return String.valueOf(userId); }
	}

	/** {@code at}: database time of the change, so follow and unfollow of one pair can be ordered. */
	public record UserFollowed(long followerId, long followeeId, Instant at) implements DomainEvent {
		public String topic() { return Topics.USER_FOLLOWED; }
		public String key() { return String.valueOf(followerId); }
	}

	public record UserUnfollowed(long followerId, long followeeId, Instant at) implements DomainEvent {
		public String topic() { return Topics.USER_UNFOLLOWED; }
		public String key() { return String.valueOf(followerId); }
	}

	private UserEvents() {
	}

}
