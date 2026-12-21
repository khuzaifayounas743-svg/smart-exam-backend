package com.smartexam.backend.repository;

import com.smartexam.backend.entity.ExamAttemptStart;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.Optional;

@Repository
public interface ExamAttemptStartRepository extends JpaRepository<ExamAttemptStart, Long> {
    Optional<ExamAttemptStart> findByExamIdAndRollNo(Long examId, Integer rollNo);
}
