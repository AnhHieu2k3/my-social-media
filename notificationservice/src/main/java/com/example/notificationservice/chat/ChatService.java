package com.example.notificationservice.chat;

import java.time.Instant;
import java.util.List;

import com.example.common.web.CursorPage;
import com.example.common.web.Errors;
import com.example.notificationservice.push.Pusher;
import com.example.notificationservice.replica.UserCards;
import com.example.notificationservice.replica.UserCards.UserView;

import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

/** One-to-one direct messages. New messages are pushed live to both participants. */
@Service
@Transactional(readOnly = true)
public class ChatService {

	public static final String QUEUE = "/queue/messages";

	/** Live "someone is typing" signals; not stored. */
	public static final String TYPING_QUEUE = "/queue/typing";

	/** Live read receipts: the other person has read up to a message. */
	public static final String READ_QUEUE = "/queue/read";

	public record MessageView(long id, long conversationId, long senderId, UserView sender, String text,
			Instant createdAt) {
	}

	/** {@code otherLastReadMessageId} lets the client show "Seen" under the last message the other person read. */
	public record ConversationView(long id, UserView other, MessageView lastMessage, long unread,
			long otherLastReadMessageId) {
	}

	public record TypingSignal(long userId) {
	}

	public record ReadReceipt(long conversationId, long userId, long lastReadMessageId) {
	}

	private final ConversationRepository conversations;

	private final MemberRepository members;

	private final MessageRepository messages;

	private final UserCards users;

	private final Pusher pusher;

	ChatService(ConversationRepository conversations, MemberRepository members, MessageRepository messages,
			UserCards users, Pusher pusher) {
		this.conversations = conversations;
		this.members = members;
		this.messages = messages;
		this.users = users;
		this.pusher = pusher;
	}

	@Transactional
	public MessageView send(long senderId, long recipientId, String text) {
		if (senderId == recipientId) {
			throw Errors.badRequest("You cannot message yourself");
		}
		if (!StringUtils.hasText(text) || text.length() > 2000) {
			throw Errors.badRequest("Message must be 1-2000 characters");
		}
		if (!this.users.exists(recipientId)) {
			throw Errors.notFound("User");
		}
		Conversation conversation = this.conversations.findByDmKey(Conversation.dmKey(senderId, recipientId))
			.orElseGet(() -> {
				Conversation c = this.conversations.save(new Conversation(Conversation.dmKey(senderId, recipientId)));
				this.members.save(new ConversationMember(c.getId(), senderId));
				this.members.save(new ConversationMember(c.getId(), recipientId));
				return c;
			});
		ChatMessage message = this.messages.save(new ChatMessage(conversation.getId(), senderId, text.strip()));
		conversation.setLastMessageAt(message.getCreatedAt());
		this.members.findById(new ConversationMember.Key(conversation.getId(), senderId))
			.ifPresent(m -> m.setLastReadMessageId(message.getId()));
		MessageView view = view(message, this.users.view(senderId));
		this.pusher.push(senderId, QUEUE, view);
		this.pusher.push(recipientId, QUEUE, view);
		return view;
	}

	/** Tells the recipient that the sender is typing. Clients show it for a few seconds. */
	public void typing(long senderId, long recipientId) {
		if (senderId != recipientId) {
			this.pusher.push(recipientId, TYPING_QUEUE, new TypingSignal(senderId));
		}
	}

	public List<ConversationView> conversations(long userId) {
		return this.conversations.forUser(userId, Limit.of(50)).stream().map(c -> {
			List<ConversationMember> pair = this.members.findByConversationId(c.getId());
			long otherId = pair.stream().map(ConversationMember::getUserId).filter(id -> id != userId).findFirst().orElse(userId);
			long lastRead = lastRead(pair, userId);
			UserView other = this.users.view(otherId);
			MessageView last = this.messages.findFirstByConversationIdOrderByIdDesc(c.getId())
				.map(m -> view(m, m.getSenderId() == otherId ? other : null))
				.orElse(null);
			return new ConversationView(c.getId(), other, last, this.messages.countUnread(c.getId(), lastRead, userId),
					lastRead(pair, otherId));
		}).toList();
	}

	private static long lastRead(List<ConversationMember> pair, long userId) {
		return pair.stream()
			.filter(m -> m.getUserId() == userId)
			.mapToLong(ConversationMember::getLastReadMessageId)
			.findFirst()
			.orElse(0);
	}

	/** Messages newest first; pass nextCursor to load older ones. */
	public CursorPage<MessageView> messages(long userId, long conversationId, String cursor, int limit) {
		member(userId, conversationId);
		long beforeId = Long.MAX_VALUE;
		if (StringUtils.hasText(cursor)) {
			try {
				beforeId = Long.parseLong(cursor);
			}
			catch (NumberFormatException ex) {
				throw Errors.badRequest("Invalid cursor");
			}
		}
		List<ChatMessage> page = this.messages.page(conversationId, beforeId, Limit.of(limit));
		String next = page.size() == limit ? String.valueOf(page.get(page.size() - 1).getId()) : null;
		return new CursorPage<>(page.stream().map(m -> view(m, null)).toList(), next);
	}

	/** Marks everything in the conversation as read and sends a read receipt to the other person. */
	@Transactional
	public void markRead(long userId, long conversationId) {
		ConversationMember member = member(userId, conversationId);
		this.messages.findFirstByConversationIdOrderByIdDesc(conversationId).ifPresent(m -> {
			if (m.getId() <= member.getLastReadMessageId()) {
				return;
			}
			member.setLastReadMessageId(m.getId());
			ReadReceipt receipt = new ReadReceipt(conversationId, userId, m.getId());
			this.members.findByConversationId(conversationId)
				.stream()
				.filter(other -> other.getUserId() != userId)
				.forEach(other -> this.pusher.push(other.getUserId(), READ_QUEUE, receipt));
		});
	}

	private ConversationMember member(long userId, long conversationId) {
		return this.members.findById(new ConversationMember.Key(conversationId, userId))
			.orElseThrow(() -> Errors.notFound("Conversation"));
	}

	/** {@code sender} is filled in for live pushes; history omits it to stay small. */
	private static MessageView view(ChatMessage m, UserView sender) {
		return new MessageView(m.getId(), m.getConversationId(), m.getSenderId(), sender, m.getText(),
				m.getCreatedAt());
	}

}
