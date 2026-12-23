package com.smartexam.backend.repository;
import com.smartexam.backend.entity.Exam;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
public interface ExamRepository extends JpaRepository<Exam, Long> {
    List<Exam> findByTeacher_TeacherId(Long teacherId);
    boolean existsByOffering_Id(Long offeringId);
    List<Exam> findByOffering_Id(Long offeringId);
    List<Exam> findByOffering_IdIn(java.util.Collection<Long> offeringIds);
    List<Exam> findByStatus(Exam.ExamStatus status);
    List<Exam> findByOffering_IdInAndStatus(java.util.Collection<Long> offeringIds, Exam.ExamStatus status);
    List<Exam> findByOffering_Teacher_TeacherId(Long teacherId);
    List<Exam> findByOffering_Section_Program_Department_University_Id(Long universityId);
    List<Exam> findByOffering_Section_Program_Department_University_IdAndStatus(Long universityId, Exam.ExamStatus status);
}
