package com.example.notificationservice.replica;

import java.time.Instant;
import java.util.Collection;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Component;

/** Looks up display data for user ids, with a placeholder for users not replicated yet. */
@Component
public class UserCards {

	public record UserView(long id, String username, String displayName, String avatarUrl) {
	}

	private final UserCardRepository repository;

	UserCards(UserCardRepository repository) {
		this.repository = repository;
	}

	/** Stores a user's display data unless a newer version is already stored (see UserEvents). */
	public void apply(long id, String username, String displayName, String avatarUrl, Instant updatedAt) {
		this.repository.apply(id, username, displayName, avatarUrl, updatedAt);
	}

	public Map<Long, UserView> views(Collection<Long> ids) {
		Map<Long, UserCard> found = this.repository.findAllById(Set.copyOf(ids))
			.stream()
			.collect(Collectors.toMap(UserCard::getId, Function.identity()));
		return ids.stream().distinct().collect(Collectors.toMap(Function.identity(), id -> {
			UserCard c = found.get(id);
			return (c != null) ? new UserView(c.getId(), c.getUsername(), c.getDisplayName(), c.getAvatarUrl())
					: new UserView(id, "user" + id, "Unknown user", null);
		}));
	}

	public boolean exists(long id) {
		return this.repository.existsById(id);
	}

	public UserView view(long id) {
		return views(Set.of(id)).get(id);
	}

}
