package com.user.userservice.user;

import java.time.Instant;
import java.util.List;

import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface FollowRepository extends JpaRepository<Follow, Follow.Key> {

	long countByFolloweeId(long followeeId);

	long countByFollowerId(long followerId);

	boolean existsByFollowerIdAndFolloweeId(long followerId, long followeeId);

	/** Followers of a user, newest first, starting after the (createdAt, followerId) cursor. */
	@Query("""
			select f from Follow f
			where f.followeeId = :userId
			  and (f.createdAt < :before or (f.createdAt = :before and f.followerId < :beforeId))
			order by f.createdAt desc, f.followerId desc
			""")
	List<Follow> followers(long userId, Instant before, long beforeId, Limit limit);

	/** Users someone follows, newest first, starting after the (createdAt, followeeId) cursor. */
	@Query("""
			select f from Follow f
			where f.followerId = :userId
			  and (f.createdAt < :before or (f.createdAt = :before and f.followeeId < :beforeId))
			order by f.createdAt desc, f.followeeId desc
			""")
	List<Follow> following(long userId, Instant before, long beforeId, Limit limit);

}
