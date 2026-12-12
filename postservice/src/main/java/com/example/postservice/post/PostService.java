package com.example.postservice.post;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import com.example.common.events.PostEvents.CommentCreated;
import com.example.common.events.PostEvents.PostCreated;
import com.example.common.events.PostEvents.PostDeleted;
import com.example.common.events.PostEvents.PostLiked;
import com.example.common.web.CursorPage;
import com.example.common.web.Errors;
import com.example.postservice.post.PostViews.AuthorView;
import com.example.postservice.post.PostViews.CommentView;
import com.example.postservice.post.PostViews.PostView;
import com.example.postservice.replica.Author;
import com.example.postservice.replica.AuthorRepository;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
@Transactional(readOnly = true)
public class PostService {

	public static final int MAX_MEDIA = 4;

	private final PostRepository posts;

	private final PostLikeRepository likes;

	private final CommentRepository comments;

	private final AuthorRepository authors;

	private final ApplicationEventPublisher events;

	PostService(PostRepository posts, PostLikeRepository likes, CommentRepository comments, AuthorRepository authors,
			ApplicationEventPublisher events) {
		this.posts = posts;
		this.likes = likes;
		this.comments = comments;
		this.authors = authors;
		this.events = events;
	}

	@Transactional
	public PostView create(long authorId, String text, List<String> mediaUrls) {
		List<String> media = mediaUrls == null ? List.of() : mediaUrls.stream().filter(StringUtils::hasText).toList();
		String body = text == null ? "" : text.strip();
		if (body.isEmpty() && media.isEmpty()) {
			throw Errors.badRequest("A post needs text or at least one image");
		}
		if (media.size() > MAX_MEDIA) {
			throw Errors.badRequest("At most " + MAX_MEDIA + " images per post");
		}
		Post post = new Post();
		post.setAuthorId(authorId);
		post.setText(body);
		post.setMediaUrls(new ArrayList<>(media));
		this.posts.save(post);
		this.events.publishEvent(new PostCreated(post.getId(), authorId, post.getCreatedAt()));
		return views(List.of(post), authorId).get(0);
	}

	public PostView get(long postId, long viewerId) {
		return views(List.of(live(postId)), viewerId).get(0);
	}

	@Transactional
	public void delete(long postId, long userId) {
		Post post = live(postId);
		if (post.getAuthorId() != userId) {
			throw Errors.forbidden("You can only delete your own posts");
		}
		post.setDeletedAt(Instant.now());
		this.events.publishEvent(new PostDeleted(postId, userId));
	}

	public CursorPage<PostView> byAuthor(long authorId, String cursor, int limit, long viewerId) {
		List<Post> page = this.posts.byAuthor(authorId, beforeId(cursor), Limit.of(limit));
		String next = page.size() == limit ? String.valueOf(page.get(page.size() - 1).getId()) : null;
		return new CursorPage<>(views(page, viewerId), next);
	}

	/** Posts for the given ids in the same order, skipping deleted ones. */
	public List<PostView> inOrder(List<Long> ids, long viewerId) {
		Map<Long, Post> byId = this.posts.findLive(ids).stream().collect(Collectors.toMap(Post::getId, Function.identity()));
		return views(ids.stream().map(byId::get).filter(Objects::nonNull).toList(), viewerId);
	}

	public boolean isLive(long postId) {
		return this.posts.findById(postId).filter(p -> !p.isDeleted()).isPresent();
	}

	/** Ids of an author's newest posts (for feed backfill / purge). */
	public List<Long> recentIds(long authorId, int limit) {
		return this.posts.recentIds(authorId, Limit.of(limit));
	}

	/**
	 * Idempotent: liking twice (even concurrently) leaves one like. The insert decides who was first, so the
	 * counter and the event change only once.
	 */
	@Transactional
	public void like(long postId, long userId) {
		Post post = live(postId);
		if (this.likes.insertIfAbsent(postId, userId) == 1) {
			this.posts.addLikes(postId, 1);
			this.events.publishEvent(new PostLiked(postId, post.getAuthorId(), userId));
		}
	}

	@Transactional
	public void unlike(long postId, long userId) {
		if (this.likes.deleteLike(postId, userId) == 1) {
			this.posts.addLikes(postId, -1);
		}
	}

	public CursorPage<CommentView> comments(long postId, String cursor, int limit) {
		live(postId);
		long afterId = StringUtils.hasText(cursor) ? parseId(cursor) : 0;
		List<Comment> page = this.comments.page(postId, afterId, Limit.of(limit));
		String next = page.size() == limit ? String.valueOf(page.get(page.size() - 1).getId()) : null;
		Map<Long, AuthorView> authorViews = authorViews(page.stream().map(Comment::getAuthorId).toList());
		return new CursorPage<>(page.stream().map(c -> commentView(c, authorViews)).toList(), next);
	}

	@Transactional
	public CommentView addComment(long postId, long authorId, String text) {
		Post post = live(postId);
		Comment comment = this.comments.save(new Comment(postId, authorId, text.strip()));
		this.posts.addComments(postId, 1);
		this.events.publishEvent(
				new CommentCreated(comment.getId(), postId, post.getAuthorId(), authorId, comment.getText()));
		return commentView(comment, authorViews(List.of(authorId)));
	}

	/** The comment's author or the post's author may delete a comment. */
	@Transactional
	public void deleteComment(long postId, long commentId, long userId) {
		Post post = live(postId);
		Comment comment = this.comments.findById(commentId)
			.filter(c -> c.getPostId() == postId)
			.orElseThrow(() -> Errors.notFound("Comment"));
		if (comment.getAuthorId() != userId && post.getAuthorId() != userId) {
			throw Errors.forbidden("You cannot delete this comment");
		}
		// A concurrent delete of the same comment removes 0 rows here; only the winner decrements the count.
		if (this.comments.deleteComment(commentId) == 1) {
			this.posts.addComments(postId, -1);
		}
	}

	private Post live(long postId) {
		return this.posts.findById(postId).filter(p -> !p.isDeleted()).orElseThrow(() -> Errors.notFound("Post"));
	}

	private List<PostView> views(List<Post> page, long viewerId) {
		if (page.isEmpty()) {
			return List.of();
		}
		Map<Long, AuthorView> authorViews = authorViews(page.stream().map(Post::getAuthorId).toList());
		Set<Long> liked = this.likes.likedAmong(viewerId, page.stream().map(Post::getId).toList());
		return page.stream()
			.map(p -> new PostView(p.getId(), authorViews.get(p.getAuthorId()), p.getText(), p.getMediaUrls(),
					p.getLikeCount(), p.getCommentCount(), liked.contains(p.getId()), p.getCreatedAt()))
			.toList();
	}

	private Map<Long, AuthorView> authorViews(Collection<Long> ids) {
		Map<Long, Author> found = this.authors.findAllById(Set.copyOf(ids))
			.stream()
			.collect(Collectors.toMap(Author::getId, Function.identity()));
		// An author can be missing for a moment if their user.registered event is still in flight.
		return ids.stream()
			.distinct()
			.collect(Collectors.toMap(Function.identity(), id -> {
				Author a = found.get(id);
				return (a != null) ? new AuthorView(a.getId(), a.getUsername(), a.getDisplayName(), a.getAvatarUrl())
						: new AuthorView(id, "user" + id, "Unknown user", null);
			}));
	}

	private static CommentView commentView(Comment c, Map<Long, AuthorView> authorViews) {
		return new CommentView(c.getId(), c.getPostId(), authorViews.get(c.getAuthorId()), c.getText(),
				c.getCreatedAt());
	}

	private static long beforeId(String cursor) {
		return StringUtils.hasText(cursor) ? parseId(cursor) : Long.MAX_VALUE;
	}

	static long parseId(String cursor) {
		try {
			return Long.parseLong(cursor);
		}
		catch (NumberFormatException ex) {
			throw Errors.badRequest("Invalid cursor");
		}
	}

}
