package com.smartexam.backend.repository;

import com.smartexam.backend.entity.Student;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.Optional;

public interface StudentRepository extends JpaRepository<Student, Integer> {
    Optional<Student> findByUser_Id(Long userId);
    boolean existsByRegistrationNoIgnoreCaseAndUser_University_Id(String registrationNo, Long universityId);
    java.util.List<Student> findBySection_Id(Long sectionId);

    @Query("SELECT MAX(s.rollNo) FROM Student s")
    Integer findMaxRollNo();
}
