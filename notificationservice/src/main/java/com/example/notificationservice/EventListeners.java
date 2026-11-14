package com.example.notificationservice;

import com.example.common.events.EventReader;
import com.example.common.events.PostEvents.CommentCreated;
import com.example.common.events.PostEvents.PostLiked;
import com.example.common.events.Topics;
import com.example.common.events.UserEvents.UserFollowed;
import com.example.common.events.UserEvents.UserRegistered;
import com.example.common.events.UserEvents.UserUpdated;
import com.example.notificationservice.notification.Notification.Type;
import com.example.notificationservice.notification.NotificationService;
import com.example.notificationservice.replica.UserCard;
import com.example.notificationservice.replica.UserCards;

import org.apache.kafka.clients.consumer.ConsumerRecord;

import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Turns activity events into notifications and keeps the local user copy up to date. Events arrive at
 * least once: user upserts are naturally repeatable, notification handlers skip ids they have seen.
 */
@Component
class EventListeners {

	private final EventReader reader;

	private final UserCards users;

	private final NotificationService notifications;

	private final ProcessedEvents processed;

	EventListeners(EventReader reader, UserCards users, NotificationService notifications,
			ProcessedEvents processed) {
		this.reader = reader;
		this.users = users;
		this.notifications = notifications;
		this.processed = processed;
	}

	@KafkaListener(topics = Topics.USER_REGISTERED)
	void userRegistered(String payload) {
		UserRegistered e = this.reader.read(payload, UserRegistered.class);
		this.users.save(new UserCard(e.userId(), e.username(), e.displayName(), e.avatarUrl()));
	}

	@KafkaListener(topics = Topics.USER_UPDATED)
	void userUpdated(String payload) {
		UserUpdated e = this.reader.read(payload, UserUpdated.class);
		this.users.save(new UserCard(e.userId(), e.username(), e.displayName(), e.avatarUrl()));
	}

	@KafkaListener(topics = Topics.USER_FOLLOWED)
	@Transactional
	public void userFollowed(ConsumerRecord<String, String> record) {
		if (this.processed.firstTime(record)) {
			UserFollowed e = this.reader.read(record.value(), UserFollowed.class);
			this.notifications.notify(e.followeeId(), Type.FOLLOW, e.followerId(), null, null);
		}
	}

	@KafkaListener(topics = Topics.POST_LIKED)
	@Transactional
	public void postLiked(ConsumerRecord<String, String> record) {
		if (this.processed.firstTime(record)) {
			PostLiked e = this.reader.read(record.value(), PostLiked.class);
			this.notifications.notify(e.postAuthorId(), Type.LIKE, e.likerId(), e.postId(), null);
		}
	}

	@KafkaListener(topics = Topics.COMMENT_CREATED)
	@Transactional
	public void commentCreated(ConsumerRecord<String, String> record) {
		if (this.processed.firstTime(record)) {
			CommentCreated e = this.reader.read(record.value(), CommentCreated.class);
			this.notifications.notify(e.postAuthorId(), Type.COMMENT, e.authorId(), e.postId(), e.text());
		}
	}

}
