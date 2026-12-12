package com.example.postservice;

import com.example.postservice.post.PostService;
import com.example.postservice.post.PostViews.CommentView;
import org.junit.jupiter.api.Test;
import org.testcontainers.junit.jupiter.Testcontainers;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;

import static org.assertj.core.api.Assertions.assertThat;

/** The same like / unlike / comment delete sent several times at once behaves as if sent once. */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
@Testcontainers(disabledWithoutDocker = true)
class PostRacesTest {

	static final int THREADS = 8;

	@Autowired
	PostService posts;

	@Autowired
	JdbcTemplate jdbc;

	@Test
	void concurrentLikesCountOnceAndPublishOneEvent() throws Exception {
		long postId = this.posts.create(910_001, "race me", null).id();
		long likerId = 910_002;

		Concurrently.run(THREADS, () -> this.posts.like(postId, likerId));

		assertThat(likeCount(postId)).isEqualTo(1);
		assertThat(likeRows(postId)).isEqualTo(1);
		assertThat(likedEvents(postId)).isEqualTo(1);

		Concurrently.run(THREADS, () -> this.posts.unlike(postId, likerId));

		assertThat(likeCount(postId)).isZero();
		assertThat(likeRows(postId)).isZero();
	}

	@Test
	void likeAgainAfterUnlikeCountsAgain() {
		long postId = this.posts.create(910_011, "again", null).id();
		this.posts.like(postId, 910_012);
		this.posts.like(postId, 910_012);
		assertThat(likeCount(postId)).isEqualTo(1);
		this.posts.unlike(postId, 910_012);
		this.posts.unlike(postId, 910_012);
		assertThat(likeCount(postId)).isZero();
		this.posts.like(postId, 910_012);
		assertThat(likeCount(postId)).isEqualTo(1);
	}

	@Test
	void concurrentCommentDeletesDecrementOnce() throws Exception {
		long authorId = 910_021;
		long postId = this.posts.create(authorId, "comment race", null).id();
		CommentView keep = this.posts.addComment(postId, 910_022, "stays");
		CommentView doomed = this.posts.addComment(postId, 910_022, "goes");

		Concurrently.run(THREADS, () -> this.posts.deleteComment(postId, doomed.id(), authorId));

		assertThat(this.jdbc.queryForObject("select comment_count from posts.posts where id = ?", Integer.class,
				postId))
			.isEqualTo(1);
		assertThat(this.jdbc.queryForObject("select count(*) from posts.comments where id = ?", Integer.class,
				keep.id()))
			.isEqualTo(1);
	}

	private int likeCount(long postId) {
		return this.jdbc.queryForObject("select like_count from posts.posts where id = ?", Integer.class, postId);
	}

	private int likeRows(long postId) {
		return this.jdbc.queryForObject("select count(*) from posts.likes where post_id = ?", Integer.class, postId);
	}

	private int likedEvents(long postId) {
		return this.jdbc.queryForObject(
				"select count(*) from posts.outbox where topic = 'post.liked' and (payload ->> 'postId')::bigint = ?",
				Integer.class, postId);
	}

}
