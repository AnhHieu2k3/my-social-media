package com.example.postservice.replica;

import java.io.Serializable;
import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** Local copy of "follower follows followee" (owned by userservice). Written by {@link FollowEdgeRepository#apply}. */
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

	/** false once unfollowed: the row stays as a tombstone so an older follow event can't bring it back. */
	@Column(nullable = false)
	private boolean active;

	/** Time of the follow/unfollow this row reflects (null for rows from events without a time). */
	@Column(name = "changed_at")
	private Instant changedAt;

	public record Key(Long followerId, Long followeeId) implements Serializable {
	}

}
