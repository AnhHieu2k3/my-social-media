package com.example.postservice.replica;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Transactional;

public interface FollowEdgeRepository extends JpaRepository<FollowEdge, FollowEdge.Key> {

	@Query("select f.followerId from FollowEdge f where f.followeeId = :userId and f.active = true")
	List<Long> followerIds(long userId);

	/**
	 * Records a follow ({@code active = true}) or unfollow ({@code false}) unless the row already reflects a
	 * newer change. An event without a time (published before times were added) is older than any timed
	 * one, so it only applies over rows that have no time either.
	 */
	@Transactional
	@Modifying
	@Query(value = """
			insert into {h-schema}follows (follower_id, followee_id, active, changed_at)
			values (:followerId, :followeeId, :active, :at)
			on conflict (follower_id, followee_id) do update
			set active = excluded.active, changed_at = excluded.changed_at
			where follows.changed_at is null or follows.changed_at < excluded.changed_at
			""", nativeQuery = true)
	int apply(long followerId, long followeeId, boolean active, Instant at);

	@Query("select f.active from FollowEdge f where f.followerId = :followerId and f.followeeId = :followeeId")
	Optional<Boolean> isActive(long followerId, long followeeId);

}
