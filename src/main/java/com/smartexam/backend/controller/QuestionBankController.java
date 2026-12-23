package com.smartexam.backend.controller;
import com.smartexam.backend.entity.*;
import com.smartexam.backend.repository.*;
import com.smartexam.backend.service.AccessService;
import com.smartexam.backend.service.ExamService;
import com.smartexam.backend.service.QuestionService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;
@RestController
@Transactional
@RequestMapping("/api/question-bank")
@CrossOrigin(origins = "*")
public class QuestionBankController {
    private final QuestionBankItemRepository bankRepository;
    private final CourseRepository courseRepository;
    private final ExamRepository examRepository;
    private final QuestionRepository questionRepository;
    private final QuestionService questionService;
    private final ExamService examService;
    private final AccessService access;
    public QuestionBankController(QuestionBankItemRepository bankRepository, CourseRepository courseRepository,
                                  ExamRepository examRepository, QuestionRepository questionRepository,
                                  QuestionService questionService, ExamService examService, AccessService access) {
        this.bankRepository = bankRepository;
        this.courseRepository = courseRepository;
        this.examRepository = examRepository;
        this.questionRepository = questionRepository;
        this.questionService = questionService;
        this.examService = examService;
        this.access = access;
    }
    private Map<String, Object> toMap(QuestionBankItem item) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", item.getId());
        m.put("courseId", item.getCourse() != null ? item.getCourse().getId() : null);
        m.put("courseName", item.getCourse() != null ? item.getCourse().getCourseName() : null);
        m.put("courseCode", item.getCourse() != null ? item.getCourse().getCourseCode() : null);
        m.put("createdByUserId", item.getCreatedBy() != null ? item.getCreatedBy().getId() : null);
        m.put("createdByName", item.getCreatedBy() != null ? item.getCreatedBy().getFullName() : null);
        m.put("questionText", item.getQuestionText());
        m.put("questionType", item.getQuestionType() != null ? item.getQuestionType().name() : null);
        m.put("optionA", item.getOptionA());
        m.put("optionB", item.getOptionB());
        m.put("optionC", item.getOptionC());
        m.put("optionD", item.getOptionD());
        m.put("correctOption", item.getCorrectOption() != null ? item.getCorrectOption().name() : null);
        m.put("correctAnswer", item.getCorrectAnswer());
        m.put("questionMarks", item.getQuestionMarks());
        m.put("difficulty", item.getDifficulty());
        m.put("topic", item.getTopic());
        m.put("createdAt", item.getCreatedAt() != null ? item.getCreatedAt().toString() : null);
        return m;
    }
    private boolean blank(String value) {
        return value == null || value.isBlank();
    }
    private String text(Map<String, Object> body, String key) {
        Object value = body.get(key);
        return value == null ? null : value.toString().trim();
    }
    private String validate(QuestionBankItem item) {
        if (blank(item.getQuestionText())) return "Question text is required";
        if (item.getQuestionMarks() == null || item.getQuestionMarks().compareTo(BigDecimal.ZERO) <= 0) {
            return "Question marks must be greater than zero";
        }
        Question.QuestionType type = item.getQuestionType() != null ? item.getQuestionType() : Question.QuestionType.MCQ;
        if (type == Question.QuestionType.MCQ) {
            if (blank(item.getOptionA()) || blank(item.getOptionB()) || blank(item.getOptionC()) || blank(item.getOptionD())) {
                return "MCQ must have all four options";
            }
            if (item.getCorrectOption() == null) return "MCQ correct option is required";
        } else if (type == Question.QuestionType.TRUE_FALSE) {
            if (item.getCorrectOption() != Question.CorrectOption.A && item.getCorrectOption() != Question.CorrectOption.B) {
                return "True/False correct option must be A (True) or B (False)";
            }
        } else if (blank(item.getCorrectAnswer())) {
            return "Model answer is required for written questions";
        }
        if (item.getDifficulty() != null && !List.of("EASY", "MEDIUM", "HARD").contains(item.getDifficulty())) {
            return "Difficulty must be EASY, MEDIUM or HARD";
        }
        return null;
    }
    private void normalise(QuestionBankItem item) {
        if (item.getQuestionType() == null) item.setQuestionType(Question.QuestionType.MCQ);
        if (item.getQuestionType() == Question.QuestionType.TRUE_FALSE) {
            item.setOptionA("True");
            item.setOptionB("False");
            item.setOptionC(null);
            item.setOptionD(null);
            item.setCorrectAnswer(null);
        }
        if (blank(item.getDifficulty())) item.setDifficulty("MEDIUM");
    }
    @GetMapping
    public ResponseEntity<?> list(HttpServletRequest request,
                                  @RequestParam(required = false) Long courseId,
                                  @RequestParam(required = false) String topic) {
        User user = access.current(request);
        access.requireRole(user, User.Role.TEACHER, User.Role.ADMIN);
        List<QuestionBankItem> items;
        if (courseId != null) {
            Course course = courseRepository.findById(courseId).orElse(null);
            if (course == null || !access.sameUniversity(user, access.courseUniversityId(course))) {
                return ResponseEntity.status(404).body(Map.of("message", "Course not found"));
            }
            items = blank(topic)
                ? bankRepository.findByCourse_IdOrderByCreatedAtDesc(courseId)
                : bankRepository.findByCourse_IdAndTopicIgnoreCaseOrderByCreatedAtDesc(courseId, topic.trim());
        } else {
            items = bankRepository.findByCourse_Department_University_IdOrderByCreatedAtDesc(access.universityId(user));
        }
        return ResponseEntity.ok(items.stream().map(this::toMap).toList());
    }
    @PostMapping
    public ResponseEntity<?> create(HttpServletRequest request, @RequestBody Map<String, Object> body) {
        User user = access.current(request);
        access.requireRole(user, User.Role.TEACHER, User.Role.ADMIN);
        if (body.get("courseId") == null) {
            return ResponseEntity.badRequest().body(Map.of("message", "Course is required"));
        }
        Course course = courseRepository.findById(Long.valueOf(body.get("courseId").toString())).orElse(null);
        if (course == null || !access.sameUniversity(user, access.courseUniversityId(course))) {
            return ResponseEntity.status(404).body(Map.of("message", "Course not found"));
        }
        QuestionBankItem item = new QuestionBankItem();
        item.setCourse(course);
        item.setCreatedBy(user);
        item.setQuestionText(text(body, "questionText"));
        String type = text(body, "questionType");
        try {
            item.setQuestionType(blank(type) ? Question.QuestionType.MCQ : Question.QuestionType.valueOf(type.toUpperCase()));
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.badRequest().body(Map.of("message", "Invalid question type"));
        }
        item.setOptionA(text(body, "optionA"));
        item.setOptionB(text(body, "optionB"));
        item.setOptionC(text(body, "optionC"));
        item.setOptionD(text(body, "optionD"));
        String correctOption = text(body, "correctOption");
        if (!blank(correctOption)) {
            try {
                item.setCorrectOption(Question.CorrectOption.valueOf(correctOption.toUpperCase()));
            } catch (IllegalArgumentException ex) {
                return ResponseEntity.badRequest().body(Map.of("message", "Correct option must be A, B, C or D"));
            }
        }
        item.setCorrectAnswer(text(body, "correctAnswer"));
        if (body.get("questionMarks") != null) {
            try {
                item.setQuestionMarks(new BigDecimal(body.get("questionMarks").toString()));
            } catch (NumberFormatException ex) {
                return ResponseEntity.badRequest().body(Map.of("message", "Question marks must be a number"));
            }
        }
        String difficulty = text(body, "difficulty");
        item.setDifficulty(blank(difficulty) ? "MEDIUM" : difficulty.toUpperCase());
        item.setTopic(text(body, "topic"));
        item.setCreatedAt(LocalDateTime.now());
        String error = validate(item);
        if (error != null) return ResponseEntity.badRequest().body(Map.of("message", error));
        normalise(item);
        return ResponseEntity.status(201).body(toMap(bankRepository.save(item)));
    }
    @DeleteMapping("/{id}")
    public ResponseEntity<?> delete(HttpServletRequest request, @PathVariable Long id) {
        User user = access.current(request);
        access.requireRole(user, User.Role.TEACHER, User.Role.ADMIN);
        QuestionBankItem item = bankRepository.findById(id).orElse(null);
        if (item == null || !access.sameUniversity(user, access.courseUniversityId(item.getCourse()))) {
            return ResponseEntity.status(404).body(Map.of("message", "Question bank item not found"));
        }
        boolean creator = item.getCreatedBy() != null && user.getId().equals(item.getCreatedBy().getId());
        if (user.getRole() != User.Role.ADMIN && !creator) {
            return ResponseEntity.status(403).body(Map.of("message", "Only the teacher who added this question or an Admin can delete it"));
        }
        bankRepository.deleteById(id);
        return ResponseEntity.ok(Map.of("message", "Question removed from bank"));
    }
    @PostMapping("/copy-to-exam")
    public ResponseEntity<?> copyToExam(HttpServletRequest request, @RequestBody Map<String, Object> body) {
        User user = access.current(request);
        access.requireRole(user, User.Role.TEACHER);
        if (body.get("examId") == null) {
            return ResponseEntity.badRequest().body(Map.of("message", "Exam is required"));
        }
        Exam exam = examRepository.findById(Long.valueOf(body.get("examId").toString())).orElse(null);
        if (exam == null) return ResponseEntity.status(404).body(Map.of("message", "Exam not found"));
        access.requireExamOwner(user, exam);
        Object rawIds = body.get("itemIds");
        if (!(rawIds instanceof List<?> idList) || idList.isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of("message", "Select at least one question from the bank"));
        }
        List<QuestionBankItem> items = new ArrayList<>();
        Set<Long> seen = new HashSet<>();
        for (Object rawId : idList) {
            Long itemId = Long.valueOf(rawId.toString());
            if (!seen.add(itemId)) continue;
            QuestionBankItem item = bankRepository.findById(itemId).orElse(null);
            if (item == null || !access.sameUniversity(user, access.courseUniversityId(item.getCourse()))) {
                return ResponseEntity.status(404).body(Map.of("message", "Question bank item not found"));
            }
            items.add(item);
        }
        try {
            examService.requireNoAttempts(exam.getId(), "changed");
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.badRequest().body(Map.of("message", String.valueOf(ex.getMessage())));
        }
        if (exam.getStatus() == Exam.ExamStatus.PUBLISHED) {
            return ResponseEntity.badRequest().body(Map.of("message", "Exam is published. Unpublish it before adding questions."));
        }
        BigDecimal selectedMarks = BigDecimal.ZERO;
        for (QuestionBankItem item : items) {
            if (item.getQuestionMarks() != null) selectedMarks = selectedMarks.add(item.getQuestionMarks());
        }
        if (exam.getTotalMarks() != null) {
            BigDecimal current = examService.sumQuestionMarks(exam.getId());
            if (current.add(selectedMarks).compareTo(exam.getTotalMarks()) > 0) {
                BigDecimal remaining = exam.getTotalMarks().subtract(current);
                if (remaining.compareTo(BigDecimal.ZERO) < 0) remaining = BigDecimal.ZERO;
                return ResponseEntity.badRequest().body(Map.of("message",
                    "Selected questions exceed the exam total. Exam total is "
                    + exam.getTotalMarks().stripTrailingZeros().toPlainString()
                    + ", already added " + current.stripTrailingZeros().toPlainString()
                    + ", selected " + selectedMarks.stripTrailingZeros().toPlainString()
                    + ", remaining " + remaining.stripTrailingZeros().toPlainString() + "."));
            }
        }
        int copied = 0;
        try {
            for (QuestionBankItem item : items) {
                Question question = new Question();
                Exam examRef = new Exam();
                examRef.setId(exam.getId());
                question.setExam(examRef);
                question.setQuestionText(item.getQuestionText());
                question.setQuestionType(item.getQuestionType());
                question.setOptionA(item.getOptionA());
                question.setOptionB(item.getOptionB());
                question.setOptionC(item.getOptionC());
                question.setOptionD(item.getOptionD());
                question.setCorrectOption(item.getCorrectOption());
                question.setCorrectAnswer(item.getCorrectAnswer());
                question.setQuestionMarks(item.getQuestionMarks());
                questionService.addQuestion(question);
                copied++;
            }
        } catch (Exception ex) {
            return ResponseEntity.badRequest().body(Map.of("message", String.valueOf(ex.getMessage())));
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("message", copied + " question(s) copied to exam");
        out.put("copied", copied);
        out.put("examId", exam.getId());
        return ResponseEntity.ok(out);
    }
    @PostMapping("/save-from-exam/{examId}")
    public ResponseEntity<?> saveFromExam(HttpServletRequest request, @PathVariable Long examId) {
        User user = access.current(request);
        access.requireRole(user, User.Role.TEACHER);
        Exam exam = examRepository.findById(examId).orElse(null);
        if (exam == null) return ResponseEntity.status(404).body(Map.of("message", "Exam not found"));
        access.requireExamOwner(user, exam);
        Course course = exam.getCourse();
        if (course == null && exam.getOffering() != null) course = exam.getOffering().getCourse();
        if (course == null) {
            return ResponseEntity.badRequest().body(Map.of("message", "Exam has no course, so its questions cannot be saved to the bank"));
        }
        int saved = 0;
        int skipped = 0;
        for (Question question : questionRepository.findByExam_Id(examId)) {
            if (bankRepository.existsByCourse_IdAndQuestionTextIgnoreCase(course.getId(), question.getQuestionText())) {
                skipped++;
                continue;
            }
            QuestionBankItem item = new QuestionBankItem();
            item.setCourse(course);
            item.setCreatedBy(user);
            item.setQuestionText(question.getQuestionText());
            item.setQuestionType(question.getQuestionType());
            item.setOptionA(question.getOptionA());
            item.setOptionB(question.getOptionB());
            item.setOptionC(question.getOptionC());
            item.setOptionD(question.getOptionD());
            item.setCorrectOption(question.getCorrectOption());
            item.setCorrectAnswer(question.getCorrectAnswer());
            item.setQuestionMarks(question.getQuestionMarks());
            item.setDifficulty("MEDIUM");
            item.setCreatedAt(LocalDateTime.now());
            bankRepository.save(item);
            saved++;
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("message", saved + " question(s) saved to bank, " + skipped + " already existed");
        out.put("saved", saved);
        out.put("skipped", skipped);
        return ResponseEntity.ok(out);
    }
}
