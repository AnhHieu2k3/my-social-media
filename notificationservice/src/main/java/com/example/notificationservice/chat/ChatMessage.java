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

@Entity
@Table(name = "messages")
@Getter
@NoArgsConstructor
class ChatMessage {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "conversation_id", nullable = false)
	private long conversationId;

	@Column(name = "sender_id", nullable = false)
	private long senderId;

	@Column(nullable = false, length = 2000)
	private String text;

	@Column(name = "created_at", nullable = false, updatable = false)
	private Instant createdAt = Instant.now();

	ChatMessage(long conversationId, long senderId, String text) {
		this.conversationId = conversationId;
		this.senderId = senderId;
		this.text = text;
	}

}
