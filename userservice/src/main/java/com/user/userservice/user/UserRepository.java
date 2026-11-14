package com.user.userservice.user;

import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface UserRepository extends JpaRepository<User, Long> {

	Optional<User> findByUsernameIgnoreCase(String username);

	Optional<User> findByEmailIgnoreCase(String email);

	boolean existsByUsernameIgnoreCase(String username);

	boolean existsByEmailIgnoreCase(String email);

	/** Username prefix or display-name substring, shortest usernames first. */
	@Query("""
			select u from User u
			where lower(u.username) like lower(concat(:q, '%'))
			   or lower(u.displayName) like lower(concat('%', :q, '%'))
			order by length(u.username), u.username
			""")
	List<User> search(String q, Limit limit);

}
