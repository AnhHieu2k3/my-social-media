package com.example.postservice.post;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "posts")
@Getter
@Setter
@NoArgsConstructor
public class Post {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "author_id", nullable = false)
	private long authorId;

	@Column(nullable = false, length = 2000)
	private String text;

	@JdbcTypeCode(SqlTypes.ARRAY)
	@Column(name = "media_urls", nullable = false, columnDefinition = "text[]")
	private List<String> mediaUrls = new ArrayList<>();

	/** Counters are changed with atomic UPDATE queries, never by setting the field. */
	@Column(name = "like_count", nullable = false, insertable = false, updatable = false)
	private int likeCount;

	@Column(name = "comment_count", nullable = false, insertable = false, updatable = false)
	private int commentCount;

	@Column(name = "created_at", nullable = false, updatable = false)
	private Instant createdAt = Instant.now();

	@Column(name = "deleted_at")
	private Instant deletedAt;

	public boolean isDeleted() {
		return this.deletedAt != null;
	}

}
