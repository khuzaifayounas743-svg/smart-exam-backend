package com.smartexam.backend.repository;
import com.smartexam.backend.entity.CourseOffering;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
public interface CourseOfferingRepository extends JpaRepository<CourseOffering, Long> {
    List<CourseOffering> findByTeacher_TeacherId(Long teacherId);
    List<CourseOffering> findBySection_Program_Department_University_Id(Long universityId);
    long countBySection_Program_Department_University_Id(Long universityId);
}
