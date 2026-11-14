package com.example.notificationservice.notification;

import java.util.Map;

import com.example.common.security.CurrentUser;
import com.example.common.web.CursorPage;
import com.example.notificationservice.notification.NotificationService.NotificationView;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/notifications")
class NotificationController {

	private final NotificationService notifications;

	NotificationController(NotificationService notifications) {
		this.notifications = notifications;
	}

	@GetMapping
	CursorPage<NotificationView> list(@AuthenticationPrincipal Jwt jwt, @RequestParam(required = false) String cursor) {
		return this.notifications.page(CurrentUser.id(jwt), cursor, 20);
	}

	@GetMapping("/unread-count")
	Map<String, Long> unreadCount(@AuthenticationPrincipal Jwt jwt) {
		return Map.of("count", this.notifications.unreadCount(CurrentUser.id(jwt)));
	}

	@PostMapping("/read")
	ResponseEntity<Void> markAllRead(@AuthenticationPrincipal Jwt jwt) {
		this.notifications.markAllRead(CurrentUser.id(jwt));
		return ResponseEntity.noContent().build();
	}

}
