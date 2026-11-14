package com.example.postservice.feed;

import com.example.common.security.CurrentUser;
import com.example.common.web.CursorPage;
import com.example.postservice.post.PostViews.PostView;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
class FeedController {

	private final FeedService feed;

	FeedController(FeedService feed) {
		this.feed = feed;
	}

	/** Home timeline: own posts and posts of followed users, newest first. */
	@GetMapping("/feed")
	CursorPage<PostView> feed(@AuthenticationPrincipal Jwt jwt, @RequestParam(required = false) String cursor) {
		return this.feed.read(CurrentUser.id(jwt), cursor, 20);
	}

}
