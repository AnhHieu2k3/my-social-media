package com.example.notificationservice.chat;

import java.util.List;
import java.util.Optional;


import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

interface ConversationRepository extends JpaRepository<Conversation, Long> {

	Optional<Conversation> findByDmKey(String dmKey);

	/** A user's conversations, most recently active first. */
	@Query("""
			select c from Conversation c, ConversationMember m
			where m.conversationId = c.id and m.userId = :userId
			order by c.lastMessageAt desc
			""")
	List<Conversation> forUser(long userId, Limit limit);

}

interface MemberRepository extends JpaRepository<ConversationMember, ConversationMember.Key> {

	List<ConversationMember> findByConversationId(long conversationId);

}

interface MessageRepository extends JpaRepository<ChatMessage, Long> {

	@Query("select m from ChatMessage m where m.conversationId = :conversationId and m.id < :beforeId order by m.id desc")
	List<ChatMessage> page(long conversationId, long beforeId, Limit limit);

	Optional<ChatMessage> findFirstByConversationIdOrderByIdDesc(long conversationId);

	@Query("""
			select count(m) from ChatMessage m
			where m.conversationId = :conversationId and m.id > :afterId and m.senderId <> :userId
			""")
	long countUnread(long conversationId, long afterId, long userId);

}
