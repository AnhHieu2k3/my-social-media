package com.example.postservice.events;

import com.example.common.events.EventReader;
import com.example.common.events.PostEvents.PostCreated;
import com.example.common.events.PostEvents.PostDeleted;
import com.example.common.events.Topics;
import com.example.common.events.UserEvents.UserFollowed;
import com.example.common.events.UserEvents.UserRegistered;
import com.example.common.events.UserEvents.UserUnfollowed;
import com.example.common.events.UserEvents.UserUpdated;
import com.example.postservice.feed.FeedService;
import com.example.postservice.post.PostService;
import com.example.postservice.replica.AuthorRepository;
import com.example.postservice.replica.FollowEdgeRepository;

import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

/**
 * Keeps the local user/follow copies and the Redis feeds in sync. Events arrive at least once (outbox
 * relay), so every handler is idempotent: upserts, deletes and Redis sorted-set adds/removes give the
 * same result when repeated. No event-id bookkeeping is needed here, unlike notificationservice.
 */
@Component
class EventListeners {

	private final EventReader reader;

	private final AuthorRepository authors;

	private final FollowEdgeRepository follows;

	private final FeedService feed;

	private final PostService posts;

	EventListeners(
			EventReader reader,
			AuthorRepository authors,
			FollowEdgeRepository follows,
			FeedService feed,
			PostService posts) {
		this.reader = reader;
		this.authors = authors;
		this.follows = follows;
		this.feed = feed;
		this.posts = posts;
	}

	@KafkaListener(topics = Topics.USER_REGISTERED)
	void userRegistered(String payload) {
		UserRegistered e = this.reader.read(payload, UserRegistered.class);
		this.authors.apply(e.userId(), e.username(), e.displayName(), e.avatarUrl(), e.updatedAt());
	}

	@KafkaListener(topics = Topics.USER_UPDATED)
	void userUpdated(String payload) {
		UserUpdated e = this.reader.read(payload, UserUpdated.class);
		this.authors.apply(e.userId(), e.username(), e.displayName(), e.avatarUrl(), e.updatedAt());
	}

	@KafkaListener(topics = Topics.USER_FOLLOWED)
	void userFollowed(String payload) {
		UserFollowed e = this.reader.read(payload, UserFollowed.class);
		this.follows.apply(e.followerId(), e.followeeId(), true, e.at());
		syncFeed(e.followerId(), e.followeeId());
	}

	@KafkaListener(topics = Topics.USER_UNFOLLOWED)
	void userUnfollowed(String payload) {
		UserUnfollowed e = this.reader.read(payload, UserUnfollowed.class);
		this.follows.apply(e.followerId(), e.followeeId(), false, e.at());
		syncFeed(e.followerId(), e.followeeId());
	}

	/**
	 * Makes the follower's feed match the stored follow state, not the event: a stale event that was ignored
	 * still leaves the feed right, and a redelivery after a Redis failure repeats the work.
	 */
	private void syncFeed(long followerId, long followeeId) {
		if (this.follows.isActive(followerId, followeeId).orElse(false)) {
			this.feed.backfill(followerId, followeeId);
		}
		else {
			this.feed.purge(followerId, followeeId);
		}
	}

	@KafkaListener(topics = Topics.POST_CREATED)
	void postCreated(String payload) {
		PostCreated e = this.reader.read(payload, PostCreated.class);
		// post.deleted is another topic and may have been handled first; don't put a deleted post back.
		if (this.posts.isLive(e.postId())) {
			this.feed.fanOut(e.postId(), e.authorId());
		}
	}

	@KafkaListener(topics = Topics.POST_DELETED)
	void postDeleted(String payload) {
		PostDeleted e = this.reader.read(payload, PostDeleted.class);
		this.feed.remove(e.postId(), e.authorId());
	}

}
