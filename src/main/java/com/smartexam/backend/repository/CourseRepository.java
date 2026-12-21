package com.smartexam.backend.repository;
import com.smartexam.backend.entity.Course;
import org.springframework.data.jpa.repository.JpaRepository;
public interface CourseRepository extends JpaRepository<Course, Long> {
    boolean existsByCourseName(String courseName);
    java.util.List<Course> findByDepartment_University_Id(Long universityId);
    boolean existsByDepartment_University_IdAndCourseNameIgnoreCase(Long universityId, String courseName);
    boolean existsByDepartment_IdAndCourseCodeIgnoreCase(Long departmentId, String courseCode);
    boolean existsByDepartment_IdAndCourseCodeIgnoreCaseAndIdNot(Long departmentId, String courseCode, Long id);
    boolean existsByDepartment_IdAndCourseNameIgnoreCaseAndIdNot(Long departmentId, String courseName, Long id);
}
