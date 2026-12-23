package com.smartexam.backend.repository;
import com.smartexam.backend.entity.QuestionBankItem;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
public interface QuestionBankItemRepository extends JpaRepository<QuestionBankItem, Long> {
    List<QuestionBankItem> findByCourse_IdOrderByCreatedAtDesc(Long courseId);
    List<QuestionBankItem> findByCourse_IdAndTopicIgnoreCaseOrderByCreatedAtDesc(Long courseId, String topic);
    List<QuestionBankItem> findByCourse_Department_University_IdOrderByCreatedAtDesc(Long universityId);
    boolean existsByCourse_IdAndQuestionTextIgnoreCase(Long courseId, String questionText);
}
