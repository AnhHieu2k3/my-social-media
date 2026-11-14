package com.example.notificationservice.chat;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** A one-to-one conversation between two users. */
@Entity
@Table(name = "conversations")
@Getter
@Setter
@NoArgsConstructor
class Conversation {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "dm_key", nullable = false, unique = true, length = 50)
	private String dmKey;

	@Column(name = "created_at", nullable = false, updatable = false)
	private Instant createdAt = Instant.now();

	@Column(name = "last_message_at", nullable = false)
	private Instant lastMessageAt = Instant.now();

	Conversation(String dmKey) {
		this.dmKey = dmKey;
	}

	static String dmKey(long a, long b) {
		return Math.min(a, b) + ":" + Math.max(a, b);
	}

}
