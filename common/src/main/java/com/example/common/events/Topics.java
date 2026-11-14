package com.example.common.events;

import java.util.List;

/** Kafka topic names. Each topic carries exactly one event type, serialized as JSON. */
public final class Topics {

	public static final String USER_REGISTERED = "user.registered";
	public static final String USER_UPDATED = "user.updated";
	public static final String USER_FOLLOWED = "user.followed";
	public static final String USER_UNFOLLOWED = "user.unfollowed";
	public static final String POST_CREATED = "post.created";
	public static final String POST_DELETED = "post.deleted";
	public static final String POST_LIKED = "post.liked";
	public static final String COMMENT_CREATED = "comment.created";

	public static final List<String> ALL = List.of(USER_REGISTERED, USER_UPDATED, USER_FOLLOWED, USER_UNFOLLOWED,
			POST_CREATED, POST_DELETED, POST_LIKED, COMMENT_CREATED);

	private Topics() {
	}

}
