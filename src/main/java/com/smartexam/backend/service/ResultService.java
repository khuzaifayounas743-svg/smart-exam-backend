package com.smartexam.backend.service;

import com.smartexam.backend.entity.Enrollment;
import com.smartexam.backend.entity.Exam;
import com.smartexam.backend.entity.Student;
import com.smartexam.backend.entity.User;
import com.smartexam.backend.repository.EnrollmentRepository;
import com.smartexam.backend.repository.ExamAttemptRepository;
import com.smartexam.backend.repository.ExamRepository;
import com.smartexam.backend.repository.StudentRepository;
import com.smartexam.backend.repository.StudentResultView;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
@Transactional(readOnly = true)
public class ResultService {
    private final ExamAttemptRepository examAttemptRepository;
    private final ExamRepository examRepository;
    private final EnrollmentRepository enrollmentRepository;
    private final StudentRepository studentRepository;

    public ResultService(ExamAttemptRepository examAttemptRepository, ExamRepository examRepository,
                         EnrollmentRepository enrollmentRepository, StudentRepository studentRepository) {
        this.examAttemptRepository = examAttemptRepository;
        this.examRepository = examRepository;
        this.enrollmentRepository = enrollmentRepository;
        this.studentRepository = studentRepository;
    }

    public List<Map<String, Object>> getResultsByExamId(Long examId) {
        List<Map<String, Object>> results = new ArrayList<>();
        Set<Long> attemptedStudentIds = new HashSet<>();
        for (StudentResultView r : examAttemptRepository.findResultsByExamId(examId)) {
            results.add(toMap(r));
            if (r.getStudentId() != null) attemptedStudentIds.add(r.getStudentId());
        }
        Exam exam = examRepository.findById(examId).orElse(null);
        if (exam != null && exam.getEndTime() != null && LocalDateTime.now().isAfter(exam.getEndTime())
                && exam.getOffering() != null && exam.getOffering().getId() != null) {
            for (Enrollment enrollment : enrollmentRepository.findByOffering_IdAndStatus(exam.getOffering().getId(), "ENROLLED")) {
                if (enrollment.getRollNo() == null) continue;
                Student student = studentRepository.findById(enrollment.getRollNo()).orElse(null);
                if (student == null || student.getUser() == null || student.getUser().getId() == null) continue;
                if (attemptedStudentIds.contains(student.getUser().getId())) continue;
                results.add(absentResult(exam, student));
            }
        }
        sortByMarksDesc(results);
        return results;
    }

    public List<Map<String, Object>> getResultsByStudentId(Long studentId) {
        List<Map<String, Object>> results = new ArrayList<>();
        Set<Long> attemptedExamIds = new HashSet<>();
        for (StudentResultView r : examAttemptRepository.findResultsByStudentId(studentId)) {
            results.add(maskIfUnreleased(r));
            if (r.getExamId() != null) attemptedExamIds.add(r.getExamId());
        }
        Student student = studentRepository.findByUser_Id(studentId).orElse(null);
        if (student != null && student.getRollNo() != null) {
            List<Long> offeringIds = new ArrayList<>();
            for (Enrollment enrollment : enrollmentRepository.findByRollNoAndStatus(student.getRollNo(), "ENROLLED")) {
                if (enrollment.getOffering() != null && enrollment.getOffering().getId() != null) {
                    offeringIds.add(enrollment.getOffering().getId());
                }
            }
            if (!offeringIds.isEmpty()) {
                for (Exam exam : examRepository.findByOffering_IdInAndStatus(offeringIds, Exam.ExamStatus.PUBLISHED)) {
                    if (exam.getId() == null || attemptedExamIds.contains(exam.getId())) continue;
                    if (exam.getEndTime() == null || !LocalDateTime.now().isAfter(exam.getEndTime())) continue;
                    results.add(maskMapIfUnreleased(absentResult(exam, student), exam));
                }
            }
        }
        return results;
    }

    private Map<String, Object> toMap(StudentResultView r) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("attemptId", r.getAttemptId());
        map.put("examId", r.getExamId());
        map.put("examTitle", r.getExamTitle());
        map.put("studentId", r.getStudentId());
        map.put("studentName", r.getStudentName());
        map.put("studentEmail", r.getStudentEmail());
        map.put("obtainedMarks", r.getObtainedMarks());
        map.put("totalMarks", r.getTotalMarks());
        map.put("percentage", r.getPercentage());
        map.put("grade", r.getGrade());
        map.put("resultStatus", r.getResultStatus());
        map.put("status", r.getStatus());
        map.put("evaluationStatus", r.getEvaluationStatus());
        map.put("submittedAt", r.getSubmittedAt() != null ? r.getSubmittedAt().toString() : null);
        return map;
    }

    private Map<String, Object> maskIfUnreleased(StudentResultView r) {
        Map<String, Object> map = toMap(r);
        if (r.getExamId() == null) return map;
        Exam exam = examRepository.findById(r.getExamId()).orElse(null);
        return maskMapIfUnreleased(map, exam);
    }

    private Map<String, Object> maskMapIfUnreleased(Map<String, Object> map, Exam exam) {
        if (exam == null || exam.isResultsReleasedEffective()) return map;
        if ("PENDING".equals(map.get("evaluationStatus"))) return map;
        map.put("obtainedMarks", null);
        map.put("percentage", null);
        map.put("grade", null);
        map.put("resultStatus", "NOT_RELEASED");
        map.put("evaluationStatus", "NOT_RELEASED");
        return map;
    }

    private Map<String, Object> absentResult(Exam exam, Student student) {
        User user = student.getUser();
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("attemptId", null);
        map.put("examId", exam.getId());
        map.put("examTitle", exam.getTitle());
        map.put("studentId", user != null ? user.getId() : null);
        map.put("studentName", user != null ? user.getFullName() : null);
        map.put("studentEmail", user != null ? user.getEmail() : null);
        map.put("obtainedMarks", BigDecimal.ZERO);
        map.put("totalMarks", exam.getTotalMarks() != null ? exam.getTotalMarks() : BigDecimal.ZERO);
        map.put("percentage", BigDecimal.ZERO);
        map.put("grade", "F");
        map.put("resultStatus", "FAIL");
        map.put("status", "ABSENT");
        map.put("evaluationStatus", "EVALUATED");
        map.put("submittedAt", null);
        return map;
    }

    private void sortByMarksDesc(List<Map<String, Object>> results) {
        int n = results.size();
        for (int i = 0; i < n - 1; i++) {
            for (int j = 0; j < n - i - 1; j++) {
                BigDecimal marks1 = toBigDecimal(results.get(j).get("obtainedMarks"));
                BigDecimal marks2 = toBigDecimal(results.get(j + 1).get("obtainedMarks"));
                if (marks1.compareTo(marks2) < 0) {
                    Map<String, Object> temp = results.get(j);
                    results.set(j, results.get(j + 1));
                    results.set(j + 1, temp);
                }
            }
        }
    }

    private BigDecimal toBigDecimal(Object value) {
        if (value instanceof BigDecimal decimal) return decimal;
        if (value instanceof Number number) return BigDecimal.valueOf(number.doubleValue());
        return BigDecimal.ZERO;
    }
}
