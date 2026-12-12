package com.user.userservice.user;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import com.example.common.events.UserEvents.UserFollowed;
import com.example.common.events.UserEvents.UserRegistered;
import com.example.common.events.UserEvents.UserUnfollowed;
import com.example.common.events.UserEvents.UserUpdated;
import com.example.common.web.CursorPage;
import com.example.common.web.Errors;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Limit;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
@Transactional(readOnly = true)
public class UserService {

	/** Path words under /users that must not be taken as usernames. */
	private static final Set<String> RESERVED = Set.of("me", "search", "admin", "api", "auth", "settings");

	private final UserRepository users;

	private final FollowRepository follows;

	private final PasswordEncoder passwords;

	private final ApplicationEventPublisher events;

	private final JdbcTemplate jdbc;

	// Schema-qualified like app.outbox.table: plain JDBC does not use Hibernate's default_schema.
	private static final String INSERT_FOLLOW = """
			insert into users.follows (follower_id, followee_id) values (?, ?)
			on conflict do nothing returning clock_timestamp()""";

	private static final String DELETE_FOLLOW = """
			delete from users.follows where follower_id = ? and followee_id = ? returning clock_timestamp()""";

	UserService(UserRepository users, FollowRepository follows, PasswordEncoder passwords,
			ApplicationEventPublisher events, JdbcTemplate jdbc) {
		this.users = users;
		this.follows = follows;
		this.passwords = passwords;
		this.events = events;
		this.jdbc = jdbc;
	}

	@Transactional
	public User register(String username, String email, String password, String displayName) {
		if (RESERVED.contains(username.toLowerCase())) {
			throw Errors.conflict("Username is not available");
		}
		if (this.users.existsByUsernameIgnoreCase(username)) {
			throw Errors.conflict("Username is already taken");
		}
		if (this.users.existsByEmailIgnoreCase(email)) {
			throw Errors.conflict("Email is already registered");
		}
		User user = new User();
		user.setUsername(username);
		user.setEmail(email.toLowerCase());
		user.setPasswordHash(this.passwords.encode(password));
		user.setDisplayName(StringUtils.hasText(displayName) ? displayName.trim() : username);
		this.users.save(user);
		this.events.publishEvent(new UserRegistered(user.getId(), user.getUsername(), user.getDisplayName(), null,
				user.getUpdatedAt()));
		return user;
	}

	public Optional<User> authenticate(String login, String password) {
		Optional<User> user = login.contains("@") ? this.users.findByEmailIgnoreCase(login)
				: this.users.findByUsernameIgnoreCase(login);
		return user.filter(u -> this.passwords.matches(password, u.getPasswordHash()));
	}

	public Optional<User> findById(long id) {
		return this.users.findById(id);
	}

	public UserResponse get(long id, long viewerId) {
		return toResponse(this.users.findById(id).orElseThrow(() -> Errors.notFound("User")), viewerId);
	}

	public UserResponse getByUsername(String username, long viewerId) {
		return toResponse(this.users.findByUsernameIgnoreCase(username).orElseThrow(() -> Errors.notFound("User")),
				viewerId);
	}

	@Transactional
	public UserResponse updateProfile(long userId, String displayName, String bio, String avatarUrl) {
		User user = this.users.findById(userId).orElseThrow(() -> Errors.notFound("User"));
		if (displayName != null) {
			if (!StringUtils.hasText(displayName)) {
				throw Errors.badRequest("Display name cannot be blank");
			}
			user.setDisplayName(displayName.trim());
		}
		if (bio != null) {
			user.setBio(StringUtils.hasText(bio) ? bio.trim() : null);
		}
		if (avatarUrl != null) {
			user.setAvatarUrl(StringUtils.hasText(avatarUrl) ? avatarUrl.trim() : null);
		}
		user.setUpdatedAt(Instant.now());
		this.events.publishEvent(
				new UserUpdated(user.getId(), user.getUsername(), user.getDisplayName(), user.getAvatarUrl(),
						user.getUpdatedAt()));
		return toResponse(user, userId);
	}

	public List<UserResponse> search(String q, int limit, long viewerId) {
		if (!StringUtils.hasText(q)) {
			return List.of();
		}
		return this.users.search(q.trim(), Limit.of(limit)).stream().map(u -> toResponse(u, viewerId)).toList();
	}

	/**
	 * Idempotent: following twice (even concurrently) leaves one follow and publishes one event. The insert
	 * decides who was first.
	 * @return true if a new follow was created, false if it already existed
	 */
	@Transactional
	public boolean follow(long followerId, long followeeId) {
		if (followerId == followeeId) {
			throw Errors.badRequest("You cannot follow yourself");
		}
		if (!this.users.existsById(followeeId)) {
			throw Errors.notFound("User");
		}
		Optional<Instant> at = changeFollow(INSERT_FOLLOW, followerId, followeeId);
		at.ifPresent(t -> this.events.publishEvent(new UserFollowed(followerId, followeeId, t)));
		return at.isPresent();
	}

	@Transactional
	public void unfollow(long followerId, long followeeId) {
		changeFollow(DELETE_FOLLOW, followerId, followeeId)
			.ifPresent(t -> this.events.publishEvent(new UserUnfollowed(followerId, followeeId, t)));
	}

	/**
	 * Runs a follow insert/delete and returns the database clock read right after it, or empty if no row
	 * changed. One clock (Postgres) and the row lock make the times of follow/unfollow of a pair increase
	 * in the order the changes commit, which consumers rely on (see UserEvents).
	 */
	private Optional<Instant> changeFollow(String sql, long followerId, long followeeId) {
		return this.jdbc.query(sql, (rs, row) -> rs.getObject(1, OffsetDateTime.class).toInstant(), followerId,
				followeeId).stream().findFirst();
	}

	public CursorPage<UserResponse> followers(long userId, String cursor, int limit, long viewerId) {
		Cursor c = Cursor.parse(cursor);
		List<Follow> page = this.follows.followers(userId, c.createdAt(), c.id(), Limit.of(limit));
		return toPage(page, Follow::getFollowerId, limit, viewerId);
	}

	public CursorPage<UserResponse> following(long userId, String cursor, int limit, long viewerId) {
		Cursor c = Cursor.parse(cursor);
		List<Follow> page = this.follows.following(userId, c.createdAt(), c.id(), Limit.of(limit));
		return toPage(page, Follow::getFolloweeId, limit, viewerId);
	}

	public UserResponse toResponse(User u, long viewerId) {
		boolean followedByMe = viewerId != u.getId() && this.follows.existsByFollowerIdAndFolloweeId(viewerId, u.getId());
		return new UserResponse(u.getId(), u.getUsername(), u.getDisplayName(), u.getBio(), u.getAvatarUrl(),
				u.getCreatedAt(), this.follows.countByFolloweeId(u.getId()), this.follows.countByFollowerId(u.getId()),
				followedByMe);
	}

	private CursorPage<UserResponse> toPage(List<Follow> page, Function<Follow, Long> otherUser, int limit,
			long viewerId) {
		Map<Long, User> byId = this.users.findAllById(page.stream().map(otherUser).toList())
			.stream()
			.collect(Collectors.toMap(User::getId, Function.identity()));
		List<UserResponse> items = page.stream()
			.map(f -> byId.get(otherUser.apply(f)))
			.filter(u -> u != null)
			.map(u -> toResponse(u, viewerId))
			.toList();
		String next = null;
		if (page.size() == limit) {
			Follow last = page.get(page.size() - 1);
			next = new Cursor(last.getCreatedAt(), otherUser.apply(last)).toString();
		}
		return new CursorPage<>(items, next);
	}

	/** Position in a follow list: "epochMicros_userId". */
	private record Cursor(Instant createdAt, long id) {

		static Cursor parse(String value) {
			if (!StringUtils.hasText(value)) {
				return new Cursor(Instant.parse("9999-12-31T00:00:00Z"), Long.MAX_VALUE);
			}
			try {
				String[] parts = value.split("_");
				long micros = Long.parseLong(parts[0]);
				return new Cursor(Instant.ofEpochSecond(micros / 1_000_000, (micros % 1_000_000) * 1_000),
						Long.parseLong(parts[1]));
			}
			catch (RuntimeException ex) {
				throw Errors.badRequest("Invalid cursor");
			}
		}

		@Override
		public String toString() {
			long micros = this.createdAt.getEpochSecond() * 1_000_000 + this.createdAt.getNano() / 1_000;
			return micros + "_" + this.id;
		}

	}

}
