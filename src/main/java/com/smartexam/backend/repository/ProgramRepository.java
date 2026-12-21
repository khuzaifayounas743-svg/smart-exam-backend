package com.smartexam.backend.repository;
import com.smartexam.backend.entity.Program;
import org.springframework.data.jpa.repository.JpaRepository;
public interface ProgramRepository extends JpaRepository<Program, Long> {
    java.util.List<Program> findByDepartment_University_Id(Long universityId);
    boolean existsByDepartment_IdAndCodeIgnoreCase(Long departmentId, String code);
    boolean existsByDepartment_IdAndCodeIgnoreCaseAndIdNot(Long departmentId, String code, Long id);
}
