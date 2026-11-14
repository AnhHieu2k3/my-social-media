package com.example.notificationservice.notification;

import java.util.List;

import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

interface NotificationRepository extends JpaRepository<Notification, Long> {

	@Query("select n from Notification n where n.userId = :userId and n.id < :beforeId order by n.id desc")
	List<Notification> page(long userId, long beforeId, Limit limit);

	long countByUserIdAndReadFalse(long userId);

	@Modifying
	@Query("update Notification n set n.read = true where n.userId = :userId and n.read = false")
	int markAllRead(long userId);

}
