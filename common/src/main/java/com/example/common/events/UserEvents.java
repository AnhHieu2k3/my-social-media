package com.example.common.events;

/** Events published by userservice. */
public final class UserEvents {

	public record UserRegistered(long userId, String username, String displayName, String avatarUrl)
			implements DomainEvent {
		public String topic() { return Topics.USER_REGISTERED; }
		public String key() { return String.valueOf(userId); }
	}

	public record UserUpdated(long userId, String username, String displayName, String avatarUrl)
			implements DomainEvent {
		public String topic() { return Topics.USER_UPDATED; }
		public String key() { return String.valueOf(userId); }
	}

	public record UserFollowed(long followerId, long followeeId) implements DomainEvent {
		public String topic() { return Topics.USER_FOLLOWED; }
		public String key() { return String.valueOf(followerId); }
	}

	public record UserUnfollowed(long followerId, long followeeId) implements DomainEvent {
		public String topic() { return Topics.USER_UNFOLLOWED; }
		public String key() { return String.valueOf(followerId); }
	}

	private UserEvents() {
	}

}
