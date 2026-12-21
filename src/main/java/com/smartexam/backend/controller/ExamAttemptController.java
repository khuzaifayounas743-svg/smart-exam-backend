package com.smartexam.backend.controller;
import com.smartexam.backend.dto.ExamSubmissionRequest;
import com.smartexam.backend.entity.*;
import com.smartexam.backend.repository.ExamRepository;
import com.smartexam.backend.service.AccessService;
import com.smartexam.backend.service.ExamAttemptService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.transaction.annotation.Transactional;
import java.util.*;
@RestController
@Transactional
@RequestMapping("/api/attempts")
@CrossOrigin(origins = "*")
public class ExamAttemptController {
    private final ExamAttemptService examAttemptService;
    private final ExamRepository examRepository;
    private final AccessService access;
    public ExamAttemptController(ExamAttemptService examAttemptService, ExamRepository examRepository, AccessService access) {
        this.examAttemptService = examAttemptService;
        this.examRepository = examRepository;
        this.access = access;
    }
    private void requireEnrolled(User user, Long examId) {
        access.requireRole(user, User.Role.STUDENT);
        Exam exam = examRepository.findById(examId).orElseThrow(() ->
            new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.NOT_FOUND, "Examination not found"));
        access.requireExamUniversity(user, exam);
        if (exam.getOffering() == null || !access.isEnrolled(user, exam.getOffering().getId())) {
            throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.FORBIDDEN, "You are not enrolled in this course offering");
        }
    }
    @GetMapping("/questions/{examId}")
    public ResponseEntity<?> getQuestions(HttpServletRequest request, @PathVariable Long examId) {
        User user = access.current(request);
        requireEnrolled(user, examId);
        return ResponseEntity.ok(examAttemptService.getStudentQuestions(user.getId(), examId));
    }
    @GetMapping("/attempted/{userId}")
    public ResponseEntity<?> getAttempted(HttpServletRequest request, @PathVariable Long userId) {
        User user = access.current(request);
        access.requireRole(user, User.Role.STUDENT);
        return ResponseEntity.ok(examAttemptService.getAttemptedExamIds(user.getId()));
    }
    @GetMapping("/history")
    public ResponseEntity<?> history(HttpServletRequest request) {
        User user = access.current(request);
        access.requireRole(user, User.Role.STUDENT);
        return ResponseEntity.ok(examAttemptService.getHistory(user.getId()));
    }
    @PostMapping("/submit")
    public ResponseEntity<?> submit(HttpServletRequest request, @RequestBody ExamSubmissionRequest body) {
        User user = access.current(request);
        requireEnrolled(user, body.getExamId());
        return ResponseEntity.ok(examAttemptService.submitExam(user.getId(), body));
    }
}
