package com.smartexam.backend.controller;
import com.smartexam.backend.entity.*;
import com.smartexam.backend.repository.ExamRepository;
import com.smartexam.backend.service.AccessService;
import com.smartexam.backend.service.ResultService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.transaction.annotation.Transactional;
import java.util.Map;
@RestController
@Transactional
@RequestMapping("/api/results")
@CrossOrigin(origins = "*")
public class ResultController {
    private final ResultService resultService;
    private final ExamRepository examRepository;
    private final com.smartexam.backend.repository.UserRepository userRepository;
    private final AccessService access;
    public ResultController(ResultService resultService, ExamRepository examRepository,
                            com.smartexam.backend.repository.UserRepository userRepository, AccessService access) {
        this.resultService = resultService;
        this.examRepository = examRepository;
        this.userRepository = userRepository;
        this.access = access;
    }
    @GetMapping("/student/{studentId}")
    public ResponseEntity<?> getByStudent(HttpServletRequest request, @PathVariable Long studentId) {
        User user = access.current(request);
        if (user.getRole() == User.Role.STUDENT) {
            return ResponseEntity.ok(resultService.getResultsByStudentId(user.getId()));
        }
        access.requireRole(user, User.Role.ADMIN);
        User target = userRepository.findById(studentId).orElse(null);
        if (target == null || !access.sameUniversity(user, target.getUniversity() != null ? target.getUniversity().getId() : null)) {
            return ResponseEntity.status(404).body(Map.of("message", "Student not found"));
        }
        return ResponseEntity.ok(resultService.getResultsByStudentId(studentId));
    }
    @GetMapping("/exam/{examId}")
    public ResponseEntity<?> getByExam(HttpServletRequest request, @PathVariable Long examId) {
        User user = access.current(request);
        Exam exam = examRepository.findById(examId).orElse(null);
        if (exam == null) return ResponseEntity.status(404).body(Map.of("message", "Exam not found"));
        if (user.getRole() == User.Role.ADMIN) access.requireExamUniversity(user, exam);
        else access.requireExamOwner(user, exam);
        return ResponseEntity.ok(resultService.getResultsByExamId(examId));
    }
}
