package com.smartexam.backend.repository;
import com.smartexam.backend.entity.Department;
import org.springframework.data.jpa.repository.JpaRepository;
public interface DepartmentRepository extends JpaRepository<Department, Long> {
    java.util.List<Department> findByUniversity_Id(Long universityId);
    boolean existsByUniversity_IdAndCodeIgnoreCase(Long universityId, String code);
}
