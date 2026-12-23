package com.smartexam.backend.repository;
import com.smartexam.backend.entity.QuestionAttempt;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
public interface QuestionAttemptRepository extends JpaRepository<QuestionAttempt, Long> {
    List<QuestionAttempt> findByAttemptId(Long attemptId);
    List<QuestionAttempt> findByAttemptIdIn(java.util.Collection<Long> attemptIds);
    List<QuestionAttempt> findByMarkingStatusOrderByIdAsc(String markingStatus);
    List<QuestionAttempt> findByMarkingStatusInOrderByIdAsc(List<String> markingStatuses);
}
