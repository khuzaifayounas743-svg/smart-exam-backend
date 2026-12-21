package com.smartexam.backend.repository;
import com.smartexam.backend.entity.ExamMaterial;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
public interface ExamMaterialRepository extends JpaRepository<ExamMaterial, Long> {
    List<ExamMaterial> findByExamIdOrderByUploadedAtDesc(Long examId);
    List<ExamMaterial> findByOfferingIdInOrderByUploadedAtDesc(java.util.Collection<Long> offeringIds);
    List<ExamMaterial> findByTeacherIdOrderByUploadedAtDesc(Long teacherId);
    boolean existsByOfferingId(Long offeringId);
    List<ExamMaterial> findByTeacherId(Long teacherId);
    List<ExamMaterial> findAllByOrderByUploadedAtDesc();
}
