package com.example.notificationservice.chat;

import java.security.Principal;
import java.util.List;

import com.example.common.security.CurrentUser;
import com.example.common.web.CursorPage;
import com.example.notificationservice.chat.ChatService.ConversationView;
import com.example.notificationservice.chat.ChatService.MessageView;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/messages")
class ChatController {

	private final ChatService chat;

	ChatController(ChatService chat) {
		this.chat = chat;
	}

	record SendRequest(long recipientId, @NotBlank @Size(max = 2000) String text) {
	}

	@PostMapping
	ResponseEntity<MessageView> send(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody SendRequest req) {
		return ResponseEntity.status(HttpStatus.CREATED)
			.body(this.chat.send(CurrentUser.id(jwt), req.recipientId(), req.text()));
	}

	/** Same as POST /messages, over the WebSocket: SEND to /app/chat.send. */
	@MessageMapping("/chat.send")
	void sendOverWebSocket(Principal user, SendRequest req) {
		this.chat.send(Long.parseLong(user.getName()), req.recipientId(), req.text());
	}

	record TypingRequest(long recipientId) {
	}

	/** "I'm typing" signal: SEND to /app/chat.typing with {recipientId}. Clients send it at most every few seconds. */
	@MessageMapping("/chat.typing")
	void typing(Principal user, TypingRequest req) {
		this.chat.typing(Long.parseLong(user.getName()), req.recipientId());
	}

	@GetMapping("/conversations")
	List<ConversationView> conversations(@AuthenticationPrincipal Jwt jwt) {
		return this.chat.conversations(CurrentUser.id(jwt));
	}

	@GetMapping("/conversations/{id}")
	CursorPage<MessageView> messages(@AuthenticationPrincipal Jwt jwt, @PathVariable long id,
			@RequestParam(required = false) String cursor) {
		return this.chat.messages(CurrentUser.id(jwt), id, cursor, 30);
	}

	@PostMapping("/conversations/{id}/read")
	ResponseEntity<Void> markRead(@AuthenticationPrincipal Jwt jwt, @PathVariable long id) {
		this.chat.markRead(CurrentUser.id(jwt), id);
		return ResponseEntity.noContent().build();
	}

}
