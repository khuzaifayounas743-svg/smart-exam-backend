package com.smartexam.backend.repository;

import com.smartexam.backend.entity.ExamAttempt;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import java.util.List;

@Repository
public interface ExamAttemptRepository extends JpaRepository<ExamAttempt, Long> {
    boolean existsByExamIdAndRollNo(Long examId, Integer rollNo);
    boolean existsByExamId(Long examId);
    List<ExamAttempt> findByExamId(Long examId);
    List<ExamAttempt> findByExamIdIn(java.util.Collection<Long> examIds);
    boolean existsByRollNo(Integer rollNo);
    boolean existsByExamIdIn(java.util.Collection<Long> examIds);
    @Query("SELECT MAX(ea.rollNo) FROM ExamAttempt ea")
    Integer findMaxRollNo();
    List<ExamAttempt> findByRollNoOrderByAttemptEndDesc(Integer rollNo);

    @Query("SELECT ea.examId FROM ExamAttempt ea WHERE ea.rollNo = :rollNo")
    List<Long> findAttemptedExamIdsByRollNo(@Param("rollNo") Integer rollNo);

    @Query(value = """
        SELECT a.attempt_id AS attemptId, e.exam_id AS examId, e.title AS examTitle,
               u.user_id AS studentId, u.name AS studentName, u.email AS studentEmail,
               r.marks_obtained AS obtainedMarks, e.total_marks AS totalMarks,
               r.percentage AS percentage, r.grade AS grade, r.pass_fail_status AS resultStatus,
               a.status AS status, r.evaluation_status AS evaluationStatus, a.attempt_end AS submittedAt
        FROM attempt a
        INNER JOIN exam e ON a.exam_id = e.exam_id
        INNER JOIN student s ON a.roll_no = s.roll_no
        INNER JOIN users u ON s.user_id = u.user_id
        INNER JOIN result r ON r.attempt_id = a.attempt_id AND r.user_id = u.user_id
        WHERE a.exam_id = :examId
        ORDER BY a.attempt_end DESC
        """, nativeQuery = true)
    List<StudentResultView> findResultsByExamId(@Param("examId") Long examId);

    @Query(value = """
        SELECT a.attempt_id AS attemptId, e.exam_id AS examId, e.title AS examTitle,
               u.user_id AS studentId, u.name AS studentName, u.email AS studentEmail,
               r.marks_obtained AS obtainedMarks, e.total_marks AS totalMarks,
               r.percentage AS percentage, r.grade AS grade, r.pass_fail_status AS resultStatus,
               a.status AS status, r.evaluation_status AS evaluationStatus, a.attempt_end AS submittedAt
        FROM attempt a
        INNER JOIN exam e ON a.exam_id = e.exam_id
        INNER JOIN student s ON a.roll_no = s.roll_no
        INNER JOIN users u ON s.user_id = u.user_id
        INNER JOIN result r ON r.attempt_id = a.attempt_id AND r.user_id = u.user_id
        WHERE u.user_id = :userId
        ORDER BY a.attempt_end DESC
        """, nativeQuery = true)
    List<StudentResultView> findResultsByStudentId(@Param("userId") Long userId);
}
