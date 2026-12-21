package com.smartexam.backend.repository;
import com.smartexam.backend.entity.AcademicTerm;
import org.springframework.data.jpa.repository.JpaRepository;
public interface AcademicTermRepository extends JpaRepository<AcademicTerm, Long> {
    java.util.List<AcademicTerm> findByUniversity_Id(Long universityId);
    boolean existsByUniversity_IdAndNameIgnoreCase(Long universityId, String name);
}
