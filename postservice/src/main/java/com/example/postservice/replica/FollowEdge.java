package com.example.postservice.replica;

import java.io.Serializable;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** Local copy of "follower follows followee" (owned by userservice). */
@Entity
@Table(name = "follows")
@IdClass(FollowEdge.Key.class)
@Getter
@NoArgsConstructor
public class FollowEdge {

	@Id
	@Column(name = "follower_id")
	private Long followerId;

	@Id
	@Column(name = "followee_id")
	private Long followeeId;

	public FollowEdge(long followerId, long followeeId) {
		this.followerId = followerId;
		this.followeeId = followeeId;
	}

	public record Key(Long followerId, Long followeeId) implements Serializable {
	}

}
