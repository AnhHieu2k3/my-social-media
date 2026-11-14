package com.example.notificationservice.chat;

import java.io.Serializable;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "conversation_members")
@IdClass(ConversationMember.Key.class)
@Getter
@Setter
@NoArgsConstructor
class ConversationMember {

	@Id
	@Column(name = "conversation_id")
	private Long conversationId;

	@Id
	@Column(name = "user_id")
	private Long userId;

	@Column(name = "last_read_message_id", nullable = false)
	private long lastReadMessageId;

	ConversationMember(long conversationId, long userId) {
		this.conversationId = conversationId;
		this.userId = userId;
	}

	record Key(Long conversationId, Long userId) implements Serializable {
	}

}
