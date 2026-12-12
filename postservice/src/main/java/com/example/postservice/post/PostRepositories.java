package com.example.postservice.post;

import java.util.Collection;
import java.util.List;
import java.util.Set;

import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

interface PostRepository extends JpaRepository<Post, Long> {

	/** A user's posts, newest first, older than {@code beforeId}. */
	@Query("""
			select p from Post p
			where p.authorId = :authorId and p.deletedAt is null and p.id < :beforeId
			order by p.id desc
			""")
	List<Post> byAuthor(long authorId, long beforeId, Limit limit);

	@Query("select p.id from Post p where p.authorId = :authorId and p.deletedAt is null order by p.id desc")
	List<Long> recentIds(long authorId, Limit limit);

	@Query("select p from Post p where p.id in :ids and p.deletedAt is null")
	List<Post> findLive(Collection<Long> ids);

	@Modifying
	@Query("update Post p set p.likeCount = p.likeCount + :delta where p.id = :postId")
	void addLikes(long postId, int delta);

	@Modifying
	@Query("update Post p set p.commentCount = p.commentCount + :delta where p.id = :postId")
	void addComments(long postId, int delta);

}

interface PostLikeRepository extends JpaRepository<PostLike, PostLike.Key> {

	@Query("select l.postId from PostLike l where l.userId = :userId and l.postId in :postIds")
	Set<Long> likedAmong(long userId, Collection<Long> postIds);

	/** @return 1 if the like was added, 0 if it already existed (safe under concurrent requests) */
	@Modifying
	@Query(value = "insert into {h-schema}likes (post_id, user_id) values (:postId, :userId) on conflict do nothing",
			nativeQuery = true)
	int insertIfAbsent(long postId, long userId);

	/** @return 1 if a like was removed, 0 if there was none */
	@Modifying
	@Query("delete from PostLike l where l.postId = :postId and l.userId = :userId")
	int deleteLike(long postId, long userId);

}

interface CommentRepository extends JpaRepository<Comment, Long> {

	/** Comments on a post, oldest first, after {@code afterId}. */
	@Query("select c from Comment c where c.postId = :postId and c.id > :afterId order by c.id")
	List<Comment> page(long postId, long afterId, Limit limit);

	/** @return 1 if the comment was removed, 0 if someone else removed it first */
	@Modifying
	@Query("delete from Comment c where c.id = :commentId")
	int deleteComment(long commentId);

}
