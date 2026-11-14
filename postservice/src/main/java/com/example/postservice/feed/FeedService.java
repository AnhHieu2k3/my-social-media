package com.example.postservice.feed;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import com.example.common.web.CursorPage;
import com.example.common.web.Errors;
import com.example.postservice.post.PostService;
import com.example.postservice.post.PostViews.PostView;
import com.example.postservice.replica.FollowEdgeRepository;

import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ZSetOperations;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

/**
 * Home timelines, built by fan-out on write: each new post id is pushed into a Redis sorted set
 * per follower ({@code feed:<userId>}, score = post id, so newest first). Reading a feed is then
 * one Redis range query plus one batch load from Postgres.
 *
 * Fine for normal accounts; accounts with very many followers would later get "fan-out on read".
 */
@Service
public class FeedService {

	static final int MAX_FEED_SIZE = 800;

	static final int BACKFILL = 50;

	private final StringRedisTemplate redis;

	private final FollowEdgeRepository follows;

	private final PostService posts;

	FeedService(StringRedisTemplate redis, FollowEdgeRepository follows, PostService posts) {
		this.redis = redis;
		this.follows = follows;
		this.posts = posts;
	}

	/** Adds a new post to the author's own feed and every follower's feed. */
	public void fanOut(long postId, long authorId) {
		List<Long> audience = new ArrayList<>(this.follows.followerIds(authorId));
		audience.add(authorId);
		ZSetOperations<String, String> zset = this.redis.opsForZSet();
		for (long userId : audience) {
			String key = key(userId);
			zset.add(key, String.valueOf(postId), postId);
			zset.removeRange(key, 0, -(MAX_FEED_SIZE + 1));
		}
	}

	public void remove(long postId, long authorId) {
		List<Long> audience = new ArrayList<>(this.follows.followerIds(authorId));
		audience.add(authorId);
		for (long userId : audience) {
			this.redis.opsForZSet().remove(key(userId), String.valueOf(postId));
		}
	}

	/** After a follow: bring the followee's recent posts into the follower's feed. */
	public void backfill(long followerId, long followeeId) {
		String key = key(followerId);
		for (long postId : this.posts.recentIds(followeeId, BACKFILL)) {
			this.redis.opsForZSet().add(key, String.valueOf(postId), postId);
		}
		this.redis.opsForZSet().removeRange(key, 0, -(MAX_FEED_SIZE + 1));
	}

	/** After an unfollow: take the followee's posts out of the follower's feed. */
	public void purge(long followerId, long followeeId) {
		List<Long> ids = this.posts.recentIds(followeeId, MAX_FEED_SIZE);
		if (!ids.isEmpty()) {
			this.redis.opsForZSet().remove(key(followerId), ids.stream().map(String::valueOf).toArray());
		}
	}

	public CursorPage<PostView> read(long userId, String cursor, int limit) {
		double max = StringUtils.hasText(cursor) ? cursorId(cursor) - 1 : Double.POSITIVE_INFINITY;
		Set<String> raw = this.redis.opsForZSet().reverseRangeByScore(key(userId), 0, max, 0, limit);
		List<Long> ids = raw == null ? List.of() : raw.stream().map(Long::valueOf).toList();
		String next = ids.size() == limit ? String.valueOf(ids.get(ids.size() - 1)) : null;
		return new CursorPage<>(this.posts.inOrder(ids, userId), next);
	}

	private static long cursorId(String cursor) {
		try {
			return Long.parseLong(cursor);
		}
		catch (NumberFormatException ex) {
			throw Errors.badRequest("Invalid cursor");
		}
	}

	static String key(long userId) {
		return "feed:" + userId;
	}

}
