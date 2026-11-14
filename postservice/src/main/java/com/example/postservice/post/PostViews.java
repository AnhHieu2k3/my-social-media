package com.example.postservice.post;

import java.time.Instant;
import java.util.List;

/** API response shapes. */
public final class PostViews {

	public record AuthorView(long id, String username, String displayName, String avatarUrl) {
	}

	public record PostView(long id, AuthorView author, String text, List<String> mediaUrls, int likeCount,
			int commentCount, boolean likedByMe, Instant createdAt) {
	}

	public record CommentView(long id, long postId, AuthorView author, String text, Instant createdAt) {
	}

	private PostViews() {
	}

}
