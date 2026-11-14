package com.example.postservice.post;

import java.io.Serializable;
import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "likes")
@IdClass(PostLike.Key.class)
@Getter
@NoArgsConstructor
public class PostLike {

	@Id
	@Column(name = "post_id")
	private Long postId;

	@Id
	@Column(name = "user_id")
	private Long userId;

	@Column(name = "created_at", nullable = false, updatable = false)
	private Instant createdAt = Instant.now();

	public PostLike(long postId, long userId) {
		this.postId = postId;
		this.userId = userId;
	}

	public record Key(Long postId, Long userId) implements Serializable {
	}

}
