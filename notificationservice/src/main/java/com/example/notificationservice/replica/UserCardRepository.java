package com.example.notificationservice.replica;

import java.time.Instant;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Transactional;

interface UserCardRepository extends JpaRepository<UserCard, Long> {

	/**
	 * Upserts a user's display data unless the row is already newer. Equal times apply, so a redelivered
	 * event is harmless. An event without a time only applies over rows that have no time either.
	 */
	@Transactional
	@Modifying
	@Query(value = """
			insert into {h-schema}users (id, username, display_name, avatar_url, updated_at)
			values (:id, :username, :displayName, :avatarUrl, :updatedAt)
			on conflict (id) do update
			set username = excluded.username, display_name = excluded.display_name,
			    avatar_url = excluded.avatar_url, updated_at = excluded.updated_at
			where users.updated_at is null or users.updated_at <= excluded.updated_at
			""", nativeQuery = true)
	int apply(long id, String username, String displayName, String avatarUrl, Instant updatedAt);

}
