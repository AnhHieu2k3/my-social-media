package com.example.notificationservice.replica;

import org.springframework.data.jpa.repository.JpaRepository;

interface UserCardRepository extends JpaRepository<UserCard, Long> {
}
