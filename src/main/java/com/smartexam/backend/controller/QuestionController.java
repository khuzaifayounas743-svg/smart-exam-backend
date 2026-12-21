package com.smartexam.backend.controller;
import com.smartexam.backend.entity.*;
import com.smartexam.backend.repository.ExamRepository;
import com.smartexam.backend.service.AccessService;
import com.smartexam.backend.service.QuestionService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.transaction.annotation.Transactional;
import java.util.*;
@RestController
@Transactional
@RequestMapping("/api/questions")
@CrossOrigin(origins = "*")
public class QuestionController {
    private final QuestionService questionService;
    private final ExamRepository examRepository;
    private final AccessService access;
    public QuestionController(QuestionService questionService, ExamRepository examRepository, AccessService access) {
        this.questionService = questionService;
        this.examRepository = examRepository;
        this.access = access;
    }
    private Map<String, Object> toMap(Question q) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", q.getId());
        m.put("examId", q.getExam() != null ? q.getExam().getId() : null);
        m.put("questionText", q.getQuestionText());
        m.put("questionType", q.getQuestionType() != null ? q.getQuestionType().name() : null);
        m.put("optionA", q.getOptionA());
        m.put("optionB", q.getOptionB());
        m.put("optionC", q.getOptionC());
        m.put("optionD", q.getOptionD());
        m.put("correctOption", q.getCorrectOption() != null ? q.getCorrectOption().name() : null);
        m.put("correctAnswer", q.getCorrectAnswer());
        m.put("questionMarks", q.getQuestionMarks());
        return m;
    }
    private Exam examOf(Question q) {
        return examRepository.findById(q.getExam().getId()).orElseThrow(() ->
            new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.NOT_FOUND, "Exam not found"));
    }
    @GetMapping("/exam/{examId}")
    public ResponseEntity<?> getByExam(HttpServletRequest request, @PathVariable Long examId) {
        User user = access.current(request);
        Exam exam = examRepository.findById(examId).orElse(null);
        if (exam == null) return ResponseEntity.status(404).body(Map.of("message", "Exam not found"));
        if (user.getRole() == User.Role.ADMIN) access.requireExamUniversity(user, exam);
        else access.requireExamOwner(user, exam);
        return ResponseEntity.ok(questionService.getQuestionsByExam(examId).stream().map(this::toMap).toList());
    }
    @PostMapping
    public ResponseEntity<?> create(HttpServletRequest request, @RequestBody Question question) {
        User user = access.current(request);
        if (question.getExam() == null || question.getExam().getId() == null) {
            return ResponseEntity.badRequest().body(Map.of("message", "Exam id is required"));
        }
        Exam exam = examRepository.findById(question.getExam().getId()).orElse(null);
        if (exam == null) return ResponseEntity.status(404).body(Map.of("message", "Exam not found"));
        access.requireExamOwner(user, exam);
        question.setId(null);
        try {
            return ResponseEntity.status(201).body(toMap(questionService.addQuestion(question)));
        } catch (Exception ex) {
            return ResponseEntity.badRequest().body(Map.of("message", String.valueOf(ex.getMessage())));
        }
    }
    @PutMapping("/{id}")
    public ResponseEntity<?> update(HttpServletRequest request, @PathVariable Long id, @RequestBody Question question) {
        User user = access.current(request);
        access.requireExamOwner(user, examOf(questionService.getQuestionById(id)));
        try {
            return ResponseEntity.ok(toMap(questionService.updateQuestion(id, question)));
        } catch (Exception ex) {
            return ResponseEntity.badRequest().body(Map.of("message", String.valueOf(ex.getMessage())));
        }
    }
    @DeleteMapping("/{id}")
    public ResponseEntity<?> delete(HttpServletRequest request, @PathVariable Long id) {
        User user = access.current(request);
        access.requireExamOwner(user, examOf(questionService.getQuestionById(id)));
        try {
            questionService.deleteQuestion(id);
            return ResponseEntity.ok(Map.of("message", "Question deleted"));
        } catch (Exception ex) {
            return ResponseEntity.badRequest().body(Map.of("message", String.valueOf(ex.getMessage())));
        }
    }
}
