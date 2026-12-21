package com.smartexam.backend.repository;
import com.smartexam.backend.entity.AppNotification;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;
public interface AppNotificationRepository extends JpaRepository<AppNotification, Long> {
    List<AppNotification> findByUserIdOrderByCreatedAtDescIdDesc(Long userId);
    Optional<AppNotification> findByIdAndUserId(Long id, Long userId);
    long countByUserIdAndReadFalse(Long userId);
}
