package com.example.postservice.events;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import com.example.common.events.PostEvents.PostCreated;
import com.example.common.events.UserEvents.UserFollowed;
import com.example.common.events.UserEvents.UserRegistered;
import com.example.common.events.UserEvents.UserUnfollowed;
import com.example.common.events.UserEvents.UserUpdated;
import com.example.postservice.TestcontainersConfiguration;
import com.example.postservice.feed.FeedService;
import com.example.postservice.replica.FollowEdgeRepository;
import org.junit.jupiter.api.Test;
import org.testcontainers.junit.jupiter.Testcontainers;
import tools.jackson.databind.ObjectMapper;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.jdbc.core.JdbcTemplate;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * user.* events arrive on separate topics, so they can be handled out of order. The listeners are called
 * directly here, in the bad order, and the replicas and feeds must still end up matching userservice.
 */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
@Testcontainers(disabledWithoutDocker = true)
class EventOrderingTest {

	static final Instant T1 = Instant.parse("2026-01-01T00:00:00Z");

	static final Instant T2 = T1.plusSeconds(1);

	@Autowired
	EventListeners listeners;

	@Autowired
	FollowEdgeRepository follows;

	@Autowired
	FeedService feed;

	@Autowired
	StringRedisTemplate redis;

	@Autowired
	JdbcTemplate jdbc;

	@Autowired
	ObjectMapper json;

	@Test
	void unfollowHandledBeforeItsFollowLeavesNoFollow() {
		long follower = 920_001, followee = 920_002;
		long postId = insertPost(followee, null);

		this.listeners.userUnfollowed(write(new UserUnfollowed(follower, followee, T2)));
		this.listeners.userFollowed(write(new UserFollowed(follower, followee, T1)));

		assertThat(this.follows.isActive(follower, followee)).contains(false);
		assertThat(this.follows.followerIds(followee)).doesNotContain(follower);
		assertThat(feedOf(follower)).doesNotContain(String.valueOf(postId));
	}

	@Test
	void followAfterUnfollowInOrderIsActive() {
		long follower = 920_011, followee = 920_012;
		long postId = insertPost(followee, null);

		this.listeners.userFollowed(write(new UserFollowed(follower, followee, T1)));
		this.listeners.userUnfollowed(write(new UserUnfollowed(follower, followee, T2)));
		this.listeners.userFollowed(write(new UserFollowed(follower, followee, T2.plusSeconds(1))));

		assertThat(this.follows.isActive(follower, followee)).contains(true);
		assertThat(feedOf(follower)).contains(String.valueOf(postId));

		// Redelivery of the old unfollow changes nothing
		this.listeners.userUnfollowed(write(new UserUnfollowed(follower, followee, T2)));
		assertThat(this.follows.isActive(follower, followee)).contains(true);
		assertThat(feedOf(follower)).contains(String.valueOf(postId));
	}

	@Test
	void eventsWithoutTimeStillWorkButNeverOverrideTimedOnes() {
		long follower = 920_021, followee = 920_022;
		String legacyFollow = "{\"followerId\":" + follower + ",\"followeeId\":" + followee + "}";

		// Old-format events (no "at") behave as before
		this.listeners.userFollowed(legacyFollow);
		assertThat(this.follows.isActive(follower, followee)).contains(true);

		this.listeners.userUnfollowed(write(new UserUnfollowed(follower, followee, T1)));
		this.listeners.userFollowed(legacyFollow);
		assertThat(this.follows.isActive(follower, followee)).contains(false);
	}

	@Test
	void olderProfileEventDoesNotOverwriteNewerOne() {
		long userId = 920_031;
		this.listeners.userUpdated(write(new UserUpdated(userId, "carol", "Carol New", null, T2)));
		this.listeners.userRegistered(write(new UserRegistered(userId, "carol", "carol", null, T1)));

		assertThat(displayName(userId)).isEqualTo("Carol New");

		this.listeners.userUpdated(write(new UserUpdated(userId, "carol", "Carol Newer", null, T2.plusSeconds(1))));
		assertThat(displayName(userId)).isEqualTo("Carol Newer");
	}

	@Test
	void createdEventForAnAlreadyDeletedPostIsNotFannedOut() {
		long author = 920_041;
		long postId = insertPost(author, Instant.now());

		this.listeners.postCreated(write(new PostCreated(postId, author, Instant.now())));

		assertThat(feedOf(author)).doesNotContain(String.valueOf(postId));
	}

	@Test
	void fanOutReachesAllFollowersOfABigAccount() {
		long author = 930_000;
		int followers = 2_000;
		List<Object[]> rows = new ArrayList<>();
		for (int i = 1; i <= followers; i++) {
			rows.add(new Object[] { author + i, author });
		}
		this.jdbc.batchUpdate("insert into posts.follows (follower_id, followee_id) values (?, ?)", rows);
		long postId = insertPost(author, null);

		long started = System.nanoTime();
		this.feed.fanOut(postId, author);
		long millis = (System.nanoTime() - started) / 1_000_000;

		for (int i = 1; i <= followers; i++) {
			assertThat(feedOf(author + i)).as("feed of follower %d", i).contains(String.valueOf(postId));
		}
		assertThat(feedOf(author)).contains(String.valueOf(postId));
		assertThat(millis).as("fan-out to %d followers took %d ms", followers, millis).isLessThan(5_000);
	}

	private long insertPost(long authorId, Instant deletedAt) {
		return this.jdbc.queryForObject(
				"insert into posts.posts (author_id, text, deleted_at) values (?, 'hello', ?) returning id", Long.class,
				authorId, deletedAt == null ? null : java.sql.Timestamp.from(deletedAt));
	}

	private List<String> feedOf(long userId) {
		return List.copyOf(this.redis.opsForZSet().range("feed:" + userId, 0, -1));
	}

	private String displayName(long userId) {
		return this.jdbc.queryForObject("select display_name from posts.authors where id = ?", String.class, userId);
	}

	private String write(Object event) {
		return this.json.writeValueAsString(event);
	}

}
