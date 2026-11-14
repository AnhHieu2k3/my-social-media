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
import com.example.postservice.replica.Author;
import com.example.postservice.replica.AuthorRepository;
import com.example.postservice.replica.FollowEdge;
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

	EventListeners(EventReader reader, AuthorRepository authors, FollowEdgeRepository follows, FeedService feed) {
		this.reader = reader;
		this.authors = authors;
		this.follows = follows;
		this.feed = feed;
	}

	@KafkaListener(topics = Topics.USER_REGISTERED)
	void userRegistered(String payload) {
		UserRegistered e = this.reader.read(payload, UserRegistered.class);
		this.authors.save(new Author(e.userId(), e.username(), e.displayName(), e.avatarUrl()));
	}

	@KafkaListener(topics = Topics.USER_UPDATED)
	void userUpdated(String payload) {
		UserUpdated e = this.reader.read(payload, UserUpdated.class);
		this.authors.save(new Author(e.userId(), e.username(), e.displayName(), e.avatarUrl()));
	}

	@KafkaListener(topics = Topics.USER_FOLLOWED)
	void userFollowed(String payload) {
		UserFollowed e = this.reader.read(payload, UserFollowed.class);
		this.follows.save(new FollowEdge(e.followerId(), e.followeeId()));
		this.feed.backfill(e.followerId(), e.followeeId());
	}

	@KafkaListener(topics = Topics.USER_UNFOLLOWED)
	void userUnfollowed(String payload) {
		UserUnfollowed e = this.reader.read(payload, UserUnfollowed.class);
		this.follows.deleteById(new FollowEdge.Key(e.followerId(), e.followeeId()));
		this.feed.purge(e.followerId(), e.followeeId());
	}

	@KafkaListener(topics = Topics.POST_CREATED)
	void postCreated(String payload) {
		PostCreated e = this.reader.read(payload, PostCreated.class);
		this.feed.fanOut(e.postId(), e.authorId());
	}

	@KafkaListener(topics = Topics.POST_DELETED)
	void postDeleted(String payload) {
		PostDeleted e = this.reader.read(payload, PostDeleted.class);
		this.feed.remove(e.postId(), e.authorId());
	}

}
