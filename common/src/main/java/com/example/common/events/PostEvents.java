package com.example.common.events;

import java.time.Instant;

/** Events published by postservice. */
public final class PostEvents {

	public record PostCreated(long postId, long authorId, Instant createdAt) implements DomainEvent {
		public String topic() { return Topics.POST_CREATED; }
		public String key() { return String.valueOf(authorId); }
	}

	public record PostDeleted(long postId, long authorId) implements DomainEvent {
		public String topic() { return Topics.POST_DELETED; }
		public String key() { return String.valueOf(authorId); }
	}

	public record PostLiked(long postId, long postAuthorId, long likerId) implements DomainEvent {
		public String topic() { return Topics.POST_LIKED; }
		public String key() { return String.valueOf(postId); }
	}

	public record CommentCreated(long commentId, long postId, long postAuthorId, long authorId, String text)
			implements DomainEvent {
		public String topic() { return Topics.COMMENT_CREATED; }
		public String key() { return String.valueOf(postId); }
	}

	private PostEvents() {
	}

}
