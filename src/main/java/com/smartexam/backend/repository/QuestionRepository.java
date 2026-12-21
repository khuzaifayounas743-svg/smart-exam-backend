package com.smartexam.backend.repository;
import com.smartexam.backend.entity.Question;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
public interface QuestionRepository extends JpaRepository<Question, Long> {
    List<Question> findByExam_Id(Long examId);
}
