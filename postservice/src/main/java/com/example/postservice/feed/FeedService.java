package com.example.postservice.feed;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.BiConsumer;

import com.example.common.web.CursorPage;
import com.example.common.web.Errors;
import com.example.postservice.post.PostService;
import com.example.postservice.post.PostViews.PostView;
import com.example.postservice.replica.FollowEdgeRepository;

import org.springframework.data.redis.core.RedisOperations;
import org.springframework.data.redis.core.SessionCallback;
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

	static final int PIPELINE_CHUNK = 500;

	private final StringRedisTemplate redis;

	private final FollowEdgeRepository follows;

	private final PostService posts;

	FeedService(StringRedisTemplate redis, FollowEdgeRepository follows, PostService posts) {
		this.redis = redis;
		this.follows = follows;
		this.posts = posts;
	}

	/**
	 * Adds a new post to the author's own feed and every follower's feed. Redis commands are pipelined in
	 * chunks, so a large audience costs a few round trips instead of two per follower.
	 */
	public void fanOut(long postId, long authorId) {
		String member = String.valueOf(postId);
		forEachChunk(audience(authorId), (ops, userId) -> {
			String key = key(userId);
			ops.opsForZSet().add(key, member, postId);
			ops.opsForZSet().removeRange(key, 0, -(MAX_FEED_SIZE + 1));
		});
	}

	public void remove(long postId, long authorId) {
		String member = String.valueOf(postId);
		forEachChunk(audience(authorId), (ops, userId) -> ops.opsForZSet().remove(key(userId), member));
	}

	/** After a follow: bring the followee's recent posts into the follower's feed. */
	public void backfill(long followerId, long followeeId) {
		List<Long> ids = this.posts.recentIds(followeeId, BACKFILL);
		if (ids.isEmpty()) {
			return;
		}
		Set<ZSetOperations.TypedTuple<String>> tuples = new HashSet<>();
		for (long postId : ids) {
			tuples.add(ZSetOperations.TypedTuple.of(String.valueOf(postId), (double) postId));
		}
		String key = key(followerId);
		this.redis.opsForZSet().add(key, tuples);
		this.redis.opsForZSet().removeRange(key, 0, -(MAX_FEED_SIZE + 1));
	}

	/**
	 * After an unfollow: take the followee's posts out of the follower's feed. Only the newest
	 * MAX_FEED_SIZE are looked up: a feed holds at most that many entries, so older ones can't be in it.
	 */
	public void purge(long followerId, long followeeId) {
		List<Long> ids = this.posts.recentIds(followeeId, MAX_FEED_SIZE);
		if (!ids.isEmpty()) {
			this.redis.opsForZSet().remove(key(followerId), ids.stream().map(String::valueOf).toArray());
		}
	}

	private List<Long> audience(long authorId) {
		List<Long> audience = new ArrayList<>(this.follows.followerIds(authorId));
		audience.add(authorId);
		return audience;
	}

	private void forEachChunk(List<Long> userIds, BiConsumer<RedisOperations<String, String>, Long> command) {
		for (int from = 0; from < userIds.size(); from += PIPELINE_CHUNK) {
			List<Long> chunk = userIds.subList(from, Math.min(from + PIPELINE_CHUNK, userIds.size()));
			this.redis.executePipelined(new SessionCallback<Object>() {
				@Override
				@SuppressWarnings("unchecked")
				public <K, V> Object execute(RedisOperations<K, V> operations) {
					RedisOperations<String, String> ops = (RedisOperations<String, String>) operations;
					chunk.forEach(userId -> command.accept(ops, userId));
					return null;
				}
			});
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
