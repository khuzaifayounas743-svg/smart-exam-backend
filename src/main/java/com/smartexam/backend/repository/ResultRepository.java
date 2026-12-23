package com.smartexam.backend.repository;
import com.smartexam.backend.entity.Result;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;
public interface ResultRepository extends JpaRepository<Result, Long> {
    Optional<Result> findByAttemptId(Long attemptId);
    java.util.List<Result> findByUserId(Long userId);
    java.util.List<Result> findByAttemptIdIn(java.util.Collection<Long> attemptIds);
}
