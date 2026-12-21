package com.smartexam.backend.repository;
import com.smartexam.backend.entity.Enrollment;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
public interface EnrollmentRepository extends JpaRepository<Enrollment, Long> {
    List<Enrollment> findByRollNoAndStatus(Integer rollNo, String status);
    List<Enrollment> findByOffering_IdAndStatus(Long offeringId, String status);
    boolean existsByRollNoAndOffering_IdAndStatus(Integer rollNo, Long offeringId, String status);
    List<Enrollment> findByOffering_Section_Program_Department_University_Id(Long universityId);
    List<Enrollment> findByRollNo(Integer rollNo);
    boolean existsByOffering_Id(Long offeringId);
    @org.springframework.data.jpa.repository.Query("SELECT MAX(e.rollNo) FROM Enrollment e")
    Integer findMaxRollNo();
}
