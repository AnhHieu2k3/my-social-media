package com.example.notificationservice.notification;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import com.example.common.web.CursorPage;
import com.example.common.web.Errors;
import com.example.notificationservice.notification.Notification.Type;
import com.example.notificationservice.push.Pusher;
import com.example.notificationservice.replica.UserCards;
import com.example.notificationservice.replica.UserCards.UserView;

import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
@Transactional(readOnly = true)
public class NotificationService {

	public static final String QUEUE = "/queue/notifications";

	public record NotificationView(long id, String type, UserView actor, Long postId, String preview, boolean read,
			Instant createdAt) {
	}

	private final NotificationRepository notifications;

	private final UserCards users;

	private final Pusher pusher;

	NotificationService(NotificationRepository notifications, UserCards users, Pusher pusher) {
		this.notifications = notifications;
		this.users = users;
		this.pusher = pusher;
	}

	/** Stores a notification and pushes it live. Nobody is notified about their own actions. */
	@Transactional
	public void notify(long userId, Type type, long actorId, Long postId, String preview) {
		if (userId == actorId) {
			return;
		}
		String shortPreview = (preview != null && preview.length() > 200) ? preview.substring(0, 197) + "..." : preview;
		Notification n = this.notifications.save(new Notification(userId, type, actorId, postId, shortPreview));
		this.pusher.push(userId, QUEUE, view(n, Map.of(actorId, this.users.view(actorId))));
	}

	public CursorPage<NotificationView> page(long userId, String cursor, int limit) {
		long beforeId = Long.MAX_VALUE;
		if (StringUtils.hasText(cursor)) {
			try {
				beforeId = Long.parseLong(cursor);
			}
			catch (NumberFormatException ex) {
				throw Errors.badRequest("Invalid cursor");
			}
		}
		List<Notification> page = this.notifications.page(userId, beforeId, Limit.of(limit));
		Map<Long, UserView> actors = this.users.views(page.stream().map(Notification::getActorId).toList());
		String next = page.size() == limit ? String.valueOf(page.get(page.size() - 1).getId()) : null;
		return new CursorPage<>(page.stream().map(n -> view(n, actors)).toList(), next);
	}

	public long unreadCount(long userId) {
		return this.notifications.countByUserIdAndReadFalse(userId);
	}

	@Transactional
	public void markAllRead(long userId) {
		this.notifications.markAllRead(userId);
	}

	private static NotificationView view(Notification n, Map<Long, UserView> actors) {
		return new NotificationView(n.getId(), n.getType().name(), actors.get(n.getActorId()), n.getPostId(),
				n.getPreview(), n.isRead(), n.getCreatedAt());
	}

}
