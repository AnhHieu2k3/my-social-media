package com.example.notificationservice.notification;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "notifications")
@Getter
@NoArgsConstructor
public class Notification {

	public enum Type {

		FOLLOW, LIKE, COMMENT

	}

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	/** Who receives the notification. */
	@Column(name = "user_id", nullable = false)
	private long userId;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 20)
	private Type type;

	/** Who did the thing. */
	@Column(name = "actor_id", nullable = false)
	private long actorId;

	@Column(name = "post_id")
	private Long postId;

	@Column(length = 200)
	private String preview;

	@Column(nullable = false)
	private boolean read;

	@Column(name = "created_at", nullable = false, updatable = false)
	private Instant createdAt = Instant.now();

	public Notification(long userId, Type type, long actorId, Long postId, String preview) {
		this.userId = userId;
		this.type = type;
		this.actorId = actorId;
		this.postId = postId;
		this.preview = preview;
	}

}
