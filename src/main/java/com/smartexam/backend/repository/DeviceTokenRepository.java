package com.smartexam.backend.repository;
import com.smartexam.backend.entity.DeviceToken;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;
public interface DeviceTokenRepository extends JpaRepository<DeviceToken, Long> {
    List<DeviceToken> findByUser_Id(Long userId);
    Optional<DeviceToken> findByToken(String token);
    void deleteByToken(String token);
}
