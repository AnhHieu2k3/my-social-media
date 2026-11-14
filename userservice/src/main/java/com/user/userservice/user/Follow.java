package com.user.userservice.user;

import java.io.Serializable;
import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** "follower follows followee". */
@Entity
@Table(name = "follows")
@IdClass(Follow.Key.class)
@Getter
@NoArgsConstructor
public class Follow {

	@Id
	@Column(name = "follower_id")
	private Long followerId;

	@Id
	@Column(name = "followee_id")
	private Long followeeId;

	@Column(name = "created_at", nullable = false, updatable = false)
	private Instant createdAt = Instant.now();

	public Follow(long followerId, long followeeId) {
		this.followerId = followerId;
		this.followeeId = followeeId;
	}

	public record Key(Long followerId, Long followeeId) implements Serializable {
	}

}
