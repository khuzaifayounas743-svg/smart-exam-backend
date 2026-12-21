package com.smartexam.backend.repository;
import com.smartexam.backend.entity.Section;
import org.springframework.data.jpa.repository.JpaRepository;
public interface SectionRepository extends JpaRepository<Section, Long> {
    java.util.List<Section> findByProgram_Department_University_Id(Long universityId);
    boolean existsByProgram_IdAndBatchCodeIgnoreCaseAndSectionNameIgnoreCase(Long programId, String batchCode, String sectionName);
    boolean existsByProgram_IdAndBatchCodeIgnoreCaseAndSectionNameIgnoreCaseAndIdNot(Long programId, String batchCode, String sectionName, Long id);
}
