package com.example.postservice.post;

import java.util.List;

import com.example.common.security.CurrentUser;
import com.example.common.web.CursorPage;
import com.example.postservice.post.PostViews.CommentView;
import com.example.postservice.post.PostViews.PostView;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/posts")
class PostController {

	private static final int PAGE_SIZE = 20;

	private final PostService posts;

	PostController(PostService posts) {
		this.posts = posts;
	}

	record CreatePostRequest(@Size(max = 2000) String text, List<@Size(max = 500) String> mediaUrls) {
	}

	record CreateCommentRequest(@NotBlank @Size(max = 1000) String text) {
	}

	@PostMapping
	ResponseEntity<PostView> create(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody CreatePostRequest req) {
		return ResponseEntity.status(HttpStatus.CREATED)
			.body(this.posts.create(CurrentUser.id(jwt), req.text(), req.mediaUrls()));
	}

	@GetMapping("/{id}")
	PostView get(@AuthenticationPrincipal Jwt jwt, @PathVariable long id) {
		return this.posts.get(id, CurrentUser.id(jwt));
	}

	@DeleteMapping("/{id}")
	ResponseEntity<Void> delete(@AuthenticationPrincipal Jwt jwt, @PathVariable long id) {
		this.posts.delete(id, CurrentUser.id(jwt));
		return ResponseEntity.noContent().build();
	}

	@GetMapping("/user/{userId}")
	CursorPage<PostView> byUser(@AuthenticationPrincipal Jwt jwt, @PathVariable long userId,
			@RequestParam(required = false) String cursor) {
		return this.posts.byAuthor(userId, cursor, PAGE_SIZE, CurrentUser.id(jwt));
	}

	@PostMapping("/{id}/like")
	ResponseEntity<Void> like(@AuthenticationPrincipal Jwt jwt, @PathVariable long id) {
		this.posts.like(id, CurrentUser.id(jwt));
		return ResponseEntity.noContent().build();
	}

	@DeleteMapping("/{id}/like")
	ResponseEntity<Void> unlike(@AuthenticationPrincipal Jwt jwt, @PathVariable long id) {
		this.posts.unlike(id, CurrentUser.id(jwt));
		return ResponseEntity.noContent().build();
	}

	@GetMapping("/{id}/comments")
	CursorPage<CommentView> comments(@PathVariable long id, @RequestParam(required = false) String cursor) {
		return this.posts.comments(id, cursor, PAGE_SIZE);
	}

	@PostMapping("/{id}/comments")
	ResponseEntity<CommentView> comment(@AuthenticationPrincipal Jwt jwt, @PathVariable long id,
			@Valid @RequestBody CreateCommentRequest req) {
		return ResponseEntity.status(HttpStatus.CREATED).body(this.posts.addComment(id, CurrentUser.id(jwt), req.text()));
	}

	@DeleteMapping("/{id}/comments/{commentId}")
	ResponseEntity<Void> deleteComment(@AuthenticationPrincipal Jwt jwt, @PathVariable long id,
			@PathVariable long commentId) {
		this.posts.deleteComment(id, commentId, CurrentUser.id(jwt));
		return ResponseEntity.noContent().build();
	}

}
