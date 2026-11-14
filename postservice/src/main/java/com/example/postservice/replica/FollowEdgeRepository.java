package com.example.postservice.replica;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface FollowEdgeRepository extends JpaRepository<FollowEdge, FollowEdge.Key> {

	@Query("select f.followerId from FollowEdge f where f.followeeId = :userId")
	List<Long> followerIds(long userId);

}
