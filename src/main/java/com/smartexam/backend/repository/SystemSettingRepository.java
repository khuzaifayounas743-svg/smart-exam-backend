package com.smartexam.backend.repository;
import com.smartexam.backend.entity.SystemSetting;
import org.springframework.data.jpa.repository.JpaRepository;
public interface SystemSettingRepository extends JpaRepository<SystemSetting, Long> {
    java.util.Optional<SystemSetting> findFirstByUniversity_Id(Long universityId);
    java.util.Optional<SystemSetting> findFirstByUniversityIsNull();
}
