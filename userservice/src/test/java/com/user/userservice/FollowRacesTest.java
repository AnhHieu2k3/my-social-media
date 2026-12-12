package com.user.userservice;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import com.user.userservice.user.UserService;
import org.junit.jupiter.api.Test;
import org.testcontainers.junit.jupiter.Testcontainers;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;

import static org.assertj.core.api.Assertions.assertThat;

/** The same follow / unfollow sent several times at once behaves as if sent once. */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
@Testcontainers(disabledWithoutDocker = true)
class FollowRacesTest {

	static final int THREADS = 8;

	@Autowired
	UserService users;

	@Autowired
	JdbcTemplate jdbc;

	@Test
	void concurrentFollowsCreateOneFollowAndOneEvent() throws Exception {
		long dave = this.users.register("dave_race", "dave_race@example.com", "password123", null).getId();
		long erin = this.users.register("erin_race", "erin_race@example.com", "password123", null).getId();

		List<Boolean> created = concurrently(() -> this.users.follow(dave, erin));
		assertThat(created).containsOnlyOnce(true);
		assertThat(rows(dave, erin)).isEqualTo(1);
		assertThat(events("user.followed", dave, erin)).isEqualTo(1);

		concurrently(() -> {
			this.users.unfollow(dave, erin);
			return null;
		});
		assertThat(rows(dave, erin)).isZero();
		assertThat(events("user.unfollowed", dave, erin)).isEqualTo(1);

		// The unfollow is stamped later than the follow, so consumers can order them
		assertThat(this.jdbc.queryForObject("""
				select (select (payload ->> 'at')::timestamptz from users.outbox
				        where topic = 'user.followed' and (payload ->> 'followerId')::bigint = ?)
				     < (select (payload ->> 'at')::timestamptz from users.outbox
				        where topic = 'user.unfollowed' and (payload ->> 'followerId')::bigint = ?)
				""", Boolean.class, dave, dave)).isTrue();
	}

	private int rows(long follower, long followee) {
		return this.jdbc.queryForObject("select count(*) from users.follows where follower_id = ? and followee_id = ?",
				Integer.class, follower, followee);
	}

	private int events(String topic, long follower, long followee) {
		return this.jdbc.queryForObject("""
				select count(*) from users.outbox where topic = ?
				  and (payload ->> 'followerId')::bigint = ? and (payload ->> 'followeeId')::bigint = ?
				""", Integer.class, topic, follower, followee);
	}

	private static <T> List<T> concurrently(Callable<T> action) throws Exception {
		ExecutorService pool = Executors.newFixedThreadPool(THREADS);
		try {
			CountDownLatch start = new CountDownLatch(1);
			List<Future<T>> futures = new ArrayList<>();
			for (int i = 0; i < THREADS; i++) {
				futures.add(pool.submit(() -> {
					start.await();
					return action.call();
				}));
			}
			start.countDown();
			List<T> results = new ArrayList<>();
			for (Future<T> f : futures) {
				results.add(f.get(30, TimeUnit.SECONDS));
			}
			return results;
		}
		finally {
			pool.shutdownNow();
		}
	}

}
