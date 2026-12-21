package com.smartexam.backend.repository;
import com.smartexam.backend.entity.University;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;
public interface UniversityRepository extends JpaRepository<University, Long> {
    boolean existsByCodeIgnoreCase(String code);
    Optional<University> findByCodeIgnoreCase(String code);
}
