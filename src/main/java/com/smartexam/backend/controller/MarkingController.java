package com.smartexam.backend.controller;
import com.smartexam.backend.entity.*;
import com.smartexam.backend.repository.*;
import com.smartexam.backend.service.AccessService;
import com.smartexam.backend.service.ExamAttemptService;
import com.smartexam.backend.service.NotificationService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;
@RestController
@Transactional
@RequestMapping("/api/marking")
@CrossOrigin(origins = "*")
public class MarkingController {
    private final QuestionAttemptRepository questionAttempts;
    private final ExamAttemptRepository attempts;
    private final QuestionRepository questions;
    private final ExamRepository exams;
    private final ResultRepository results;
    private final StudentRepository students;
    private final AccessService access;
    private final NotificationService notificationService;
    public MarkingController(QuestionAttemptRepository questionAttempts, ExamAttemptRepository attempts,
                             QuestionRepository questions, ExamRepository exams, ResultRepository results,
                             StudentRepository students, AccessService access, NotificationService notificationService) {
        this.questionAttempts = questionAttempts;
        this.attempts = attempts;
        this.questions = questions;
        this.exams = exams;
        this.results = results;
        this.students = students;
        this.access = access;
        this.notificationService = notificationService;
    }
    private Map<String, Object> item(QuestionAttempt qa) {
        ExamAttempt attempt = attempts.findById(qa.getAttemptId()).orElse(null);
        Question question = questions.findById(qa.getQuestionId()).orElse(null);
        Exam exam = attempt != null ? exams.findById(attempt.getExamId()).orElse(null) : null;
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", qa.getId());
        m.put("attemptId", qa.getAttemptId());
        m.put("examId", exam != null ? exam.getId() : null);
        m.put("examTitle", exam != null ? exam.getTitle() : null);
        m.put("courseName", exam != null && exam.getCourse() != null ? exam.getCourse().getCourseName() : null);
        m.put("questionText", question != null ? question.getQuestionText() : null);
        m.put("questionType", question != null && question.getQuestionType() != null ? question.getQuestionType().name() : null);
        m.put("modelAnswer", question != null ? question.getCorrectAnswer() : null);
        m.put("writtenAnswer", qa.getWrittenAnswer());
        m.put("markingStatus", qa.getMarkingStatus());
        m.put("awardedMarks", qa.getAwardedMarks());
        m.put("maxMarks", question != null ? question.getQuestionMarks() : null);
        m.put("submittedAt", attempt != null && attempt.getAttemptEnd() != null ? attempt.getAttemptEnd().toString() : null);
        if (attempt != null) {
            students.findById(attempt.getRollNo()).ifPresent(s -> {
                m.put("rollNo", s.getRollNo());
                m.put("studentName", s.getUser() != null ? s.getUser().getFullName() : null);
            });
        }
        return m;
    }
    private boolean mine(User user, QuestionAttempt qa) {
        ExamAttempt attempt = attempts.findById(qa.getAttemptId()).orElse(null);
        if (attempt == null) return false;
        Exam exam = exams.findById(attempt.getExamId()).orElse(null);
        return exam != null && access.ownsExam(user, exam);
    }
    private boolean written(QuestionAttempt qa) {
        Question question = questions.findById(qa.getQuestionId()).orElse(null);
        return question != null && (question.getQuestionType() == Question.QuestionType.SHORT_ANSWER
            || question.getQuestionType() == Question.QuestionType.DESCRIPTIVE);
    }
    @GetMapping("/queue")
    public ResponseEntity<?> queue(HttpServletRequest request,
                                   @RequestParam(value = "includeMarked", required = false, defaultValue = "false") boolean includeMarked) {
        User user = access.current(request);
        access.requireRole(user, User.Role.TEACHER);
        List<QuestionAttempt> found = includeMarked
            ? questionAttempts.findByMarkingStatusInOrderByIdAsc(List.of("PENDING", "MARKED"))
            : questionAttempts.findByMarkingStatusOrderByIdAsc("PENDING");
        List<QuestionAttempt> pending = found.stream()
            .filter(qa -> written(qa) && mine(user, qa)).toList();
        Queue<QuestionAttempt> queue = new ArrayDeque<>(pending);
        List<Map<String, Object>> out = new ArrayList<>();
        while (!queue.isEmpty()) out.add(item(queue.poll()));
        return ResponseEntity.ok(out);
    }
    @PutMapping("/{id}")
    @Transactional
    public ResponseEntity<?> mark(HttpServletRequest request, @PathVariable Long id, @RequestBody Map<String, Object> body) {
        User user = access.current(request);
        access.requireRole(user, User.Role.TEACHER);
        QuestionAttempt qa = questionAttempts.findById(id).orElse(null);
        if (qa == null) return ResponseEntity.status(404).body(Map.of("message", "Answer not found"));
        if (!mine(user, qa)) return ResponseEntity.status(403).body(Map.of("message", "Forbidden"));
        Question question = questions.findById(qa.getQuestionId()).orElse(null);
        if (question != null && question.getQuestionType() != Question.QuestionType.SHORT_ANSWER
                && question.getQuestionType() != Question.QuestionType.DESCRIPTIVE) {
            return ResponseEntity.badRequest().body(Map.of("message", "Auto-graded MCQ and True/False marks cannot be changed in marking"));
        }
        if (!"PENDING".equals(qa.getMarkingStatus()) && !"MARKED".equals(qa.getMarkingStatus())) {
            return ResponseEntity.badRequest().body(Map.of("message", "Only written answers can be marked or re-marked"));
        }
        if (question == null || question.getQuestionMarks() == null || body.get("awardedMarks") == null) {
            return ResponseEntity.badRequest().body(Map.of("message", "Awarded marks are required"));
        }
        BigDecimal awarded;
        try { awarded = new BigDecimal(body.get("awardedMarks").toString()); }
        catch (Exception ex) { return ResponseEntity.badRequest().body(Map.of("message", "Invalid marks")); }
        if ((qa.getWrittenAnswer() == null || qa.getWrittenAnswer().isBlank())
                && awarded.compareTo(BigDecimal.ZERO) > 0) {
            return ResponseEntity.badRequest().body(Map.of("message", "This written answer is blank, so its marks stay zero"));
        }
        if (awarded.compareTo(BigDecimal.ZERO) < 0 || awarded.compareTo(question.getQuestionMarks()) > 0) {
            return ResponseEntity.badRequest().body(Map.of("message", "Marks must be between 0 and " + question.getQuestionMarks()));
        }
        qa.setAwardedMarks(awarded);
        qa.setIsCorrect(awarded.compareTo(BigDecimal.ZERO) > 0);
        boolean wasPending = "PENDING".equals(qa.getMarkingStatus());
        qa.setMarkingStatus("MARKED");
        questionAttempts.save(qa);
        ExamAttempt attempt = attempts.findById(qa.getAttemptId()).orElseThrow();
        Exam exam = exams.findById(attempt.getExamId()).orElseThrow();
        List<QuestionAttempt> all = questionAttempts.findByAttemptId(attempt.getId());
        boolean pending = all.stream().anyMatch(x -> "PENDING".equals(x.getMarkingStatus()));
        BigDecimal obtained = BigDecimal.ZERO;
        for (QuestionAttempt x : all) {
            if ("AUTO".equals(x.getMarkingStatus())) obtained = obtained.add(x.getQuestionMarks() == null ? BigDecimal.ZERO : x.getQuestionMarks());
            else if (x.getAwardedMarks() != null) obtained = obtained.add(x.getAwardedMarks());
        }
        if (obtained.compareTo(BigDecimal.ZERO) < 0) obtained = BigDecimal.ZERO;
        BigDecimal percentage = obtained.multiply(new BigDecimal("100")).divide(exam.getTotalMarks(), 2, RoundingMode.HALF_UP);
        boolean passed = obtained.compareTo(exam.getPassMarks()) >= 0;
        attempt.setRawScore(obtained);
        attempt.setStatus(pending ? "SUBMITTED" : "EVALUATED");
        attempts.save(attempt);
        Result result = results.findByAttemptId(attempt.getId()).orElseGet(Result::new);
        result.setAttemptId(attempt.getId());
        students.findById(attempt.getRollNo()).ifPresent(s -> result.setUserId(s.getUser().getId()));
        result.setMarksObtained(obtained);
        result.setPercentage(percentage);
        result.setGrade(pending ? null : ExamAttemptService.calculateGrade(percentage, passed));
        result.setPassFailStatus(pending ? "PENDING" : (passed ? "PASS" : "FAIL"));
        result.setEvaluationStatus(pending ? "PENDING" : "EVALUATED");
        results.save(result);
        if (!pending && wasPending) {
            students.findById(attempt.getRollNo()).ifPresent(s -> {
                if (s.getUser() != null) {
                    notificationService.notifyUser(s.getUser().getId(),
                        "Marking complete",
                        exam.isResultsReleasedEffective()
                            ? "Marking for \"" + exam.getTitle() + "\" is complete. Open My Results to view your result."
                            : "Marking for \"" + exam.getTitle() + "\" is complete. Your result will be announced by your teacher.",
                        "MARKING_COMPLETE");
                }
            });
        }
        Map<String, Object> out = item(qa);
        out.put("message", pending ? "Marks saved. More written answers are pending." : "Marking complete. Result evaluated.");
        out.put("obtainedMarks", obtained);
        out.put("evaluationStatus", result.getEvaluationStatus());
        return ResponseEntity.ok(out);
    }
}
