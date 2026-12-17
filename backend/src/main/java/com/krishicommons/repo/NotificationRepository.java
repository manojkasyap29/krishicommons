package com.krishicommons.repo;

import com.krishicommons.domain.Notification;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface NotificationRepository extends JpaRepository<Notification, String> {

    List<Notification> findByProfileIdOrderByCreatedAtDesc(String profileId, Pageable pageable);

    long countByProfileIdAndReadFalse(String profileId);

    List<Notification> findByProfileIdAndReadFalse(String profileId);
}
