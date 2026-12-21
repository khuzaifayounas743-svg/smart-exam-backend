package com.smartexam.backend.controller;
import com.smartexam.backend.entity.*;
import com.smartexam.backend.repository.*;
import com.smartexam.backend.service.AccessService;
import com.smartexam.backend.service.ExamService;
import com.smartexam.backend.service.NotificationService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;
@RestController
@Transactional
@RequestMapping("/api/exams")
@CrossOrigin(origins = "*")
public class ExamController {
    private final ExamService examService;
    private final ExamRepository examRepository;
    private final CourseOfferingRepository offeringRepository;
    private final TeacherRepository teacherRepository;
    private final AccessService access;
    private final NotificationService notificationService;
    public ExamController(ExamService examService, ExamRepository examRepository,
                          CourseOfferingRepository offeringRepository, TeacherRepository teacherRepository, AccessService access,
                          NotificationService notificationService) {
        this.examService = examService;
        this.examRepository = examRepository;
        this.offeringRepository = offeringRepository;
        this.teacherRepository = teacherRepository;
        this.access = access;
        this.notificationService = notificationService;
    }
    private Map<String, Object> toMap(Exam e) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", e.getId());
        m.put("title", e.getTitle());
        m.put("subject", e.getSubject());
        m.put("examType", e.getExamType());
        m.put("courseId", e.getCourse() != null ? e.getCourse().getId() : null);
        m.put("courseName", e.getCourse() != null ? e.getCourse().getCourseName() : null);
        m.put("courseCode", e.getCourse() != null ? e.getCourse().getCourseCode() : null);
        m.put("teacherId", e.getTeacher() != null ? e.getTeacher().getTeacherId() : null);
        m.put("teacherName", e.getTeacher() != null && e.getTeacher().getUser() != null ? e.getTeacher().getUser().getFullName() : null);
        m.put("offeringId", e.getOffering() != null ? e.getOffering().getId() : null);
        if (e.getOffering() != null) {
            Section s = e.getOffering().getSection();
            m.put("sectionLabel", s != null ? s.getBatchCode() + "-" + (s.getProgram() != null ? s.getProgram().getCode() : "") + "-" + s.getSectionName() : null);
            m.put("termName", e.getOffering().getTerm() != null ? e.getOffering().getTerm().getName() : null);
        }
        m.put("questionCount", examService.countQuestions(e.getId()));
        m.put("questionMarks", examService.sumQuestionMarks(e.getId()));
        m.put("durationMinutes", e.getDurationMinutes());
        m.put("totalMarks", e.getTotalMarks());
        m.put("passMarks", e.getPassMarks());
        m.put("negativeMarkingPerWrong", e.getNegativeMarkingPerWrong() == null ? BigDecimal.ZERO : e.getNegativeMarkingPerWrong());
        m.put("startingTime", e.getStartingTime() != null ? e.getStartingTime().toString() : null);
        m.put("endTime", e.getEndTime() != null ? e.getEndTime().toString() : null);
        m.put("status", e.getStatus() != null ? e.getStatus().name() : null);
        m.put("resultsReleased", e.isResultsReleasedEffective());
        return m;
    }
    private List<Map<String, Object>> toList(List<Exam> exams) {
        return exams.stream().map(this::toMap).toList();
    }
    private Exam find(Long id) {
        return examRepository.findById(id).orElseThrow(() ->
            new ResponseStatusException(org.springframework.http.HttpStatus.NOT_FOUND, "Exam not found"));
    }
    private void apply(Exam exam, Map<String, Object> body) {
        if (body.get("title") != null) exam.setTitle(body.get("title").toString().trim());
        if (body.get("subject") != null) exam.setSubject(body.get("subject").toString().trim());
        if (body.get("examType") != null) exam.setExamType(body.get("examType").toString().toUpperCase());
        if (body.get("durationMinutes") != null) exam.setDurationMinutes(Integer.valueOf(body.get("durationMinutes").toString()));
        if (body.get("totalMarks") != null) exam.setTotalMarks(new BigDecimal(body.get("totalMarks").toString()));
        if (body.get("passMarks") != null) exam.setPassMarks(new BigDecimal(body.get("passMarks").toString()));
        if (body.get("negativeMarkingPerWrong") != null) exam.setNegativeMarkingPerWrong(new BigDecimal(body.get("negativeMarkingPerWrong").toString()));
        if (body.get("startingTime") != null && !body.get("startingTime").toString().isBlank()) {
            exam.setStartingTime(LocalDateTime.parse(body.get("startingTime").toString()));
        }
        if (body.get("endTime") != null && !body.get("endTime").toString().isBlank()) {
            exam.setEndTime(LocalDateTime.parse(body.get("endTime").toString()));
        }
        if (body.get("resultsReleased") != null) {
            exam.setResultsReleased(Boolean.valueOf(body.get("resultsReleased").toString()));
        }
    }
    @GetMapping
    public ResponseEntity<?> getAll(HttpServletRequest request) {
        User user = access.current(request);
        if (user.getRole() == User.Role.ADMIN) return ResponseEntity.ok(toList(examRepository.findByOffering_Section_Program_Department_University_Id(access.universityId(user))));
        if (user.getRole() == User.Role.TEACHER) return ResponseEntity.ok(toList(examService.getExamsByTeacher(access.teacher(user).getTeacherId())));
        List<Long> ids = access.enrolledOfferingIds(user);
        if (ids.isEmpty()) return ResponseEntity.ok(List.of());
        return ResponseEntity.ok(toList(examRepository.findByOffering_IdInAndStatus(ids, Exam.ExamStatus.PUBLISHED)));
    }
    @GetMapping("/published")
    public ResponseEntity<?> getPublished(HttpServletRequest request) {
        User user = access.current(request);
        if (user.getRole() == User.Role.ADMIN) return ResponseEntity.ok(toList(examRepository.findByOffering_Section_Program_Department_University_IdAndStatus(access.universityId(user), Exam.ExamStatus.PUBLISHED)));
        if (user.getRole() == User.Role.TEACHER) {
            return ResponseEntity.ok(toList(examService.getExamsByTeacher(access.teacher(user).getTeacherId()).stream()
                .filter(e -> e.getStatus() == Exam.ExamStatus.PUBLISHED).toList()));
        }
        List<Long> ids = access.enrolledOfferingIds(user);
        if (ids.isEmpty()) return ResponseEntity.ok(List.of());
        return ResponseEntity.ok(toList(examRepository.findByOffering_IdInAndStatus(ids, Exam.ExamStatus.PUBLISHED)));
    }
    @GetMapping("/teacher/{teacherId}")
    public ResponseEntity<?> getByTeacher(HttpServletRequest request, @PathVariable Long teacherId) {
        User user = access.current(request);
        if (user.getRole() == User.Role.TEACHER) {
            return ResponseEntity.ok(toList(examService.getExamsByTeacher(access.teacher(user).getTeacherId())));
        }
        access.requireRole(user, User.Role.ADMIN);
        Teacher teacher = teacherRepository.findById(teacherId).orElse(null);
        if (teacher == null || teacher.getUser() == null
                || !access.sameUniversity(user, teacher.getUser().getUniversity() != null ? teacher.getUser().getUniversity().getId() : null)) {
            return ResponseEntity.status(404).body(Map.of("message", "Teacher not found"));
        }
        return ResponseEntity.ok(toList(examService.getExamsByTeacher(teacherId).stream()
            .filter(e -> access.sameUniversity(user, access.examUniversityId(e))).toList()));
    }
    @PostMapping
    public ResponseEntity<?> create(HttpServletRequest request, @RequestBody Map<String, Object> body) {
        User user = access.current(request);
        access.requireRole(user, User.Role.TEACHER);
        if (body.get("offeringId") == null) {
            return ResponseEntity.badRequest().body(Map.of("message", "Course offering is required"));
        }
        CourseOffering offering = offeringRepository.findById(Long.valueOf(body.get("offeringId").toString())).orElse(null);
        if (offering == null) return ResponseEntity.status(404).body(Map.of("message", "Offering not found"));
        access.requireOfferingOwner(user, offering);
        Exam exam = new Exam();
        apply(exam, body);
        if (exam.getSubject() == null || exam.getSubject().isBlank()) exam.setSubject(offering.getCourse().getCourseName());
        exam.setOffering(offering);
        exam.setCourse(offering.getCourse());
        exam.setTeacher(offering.getTeacher());
        exam.setStatus(Exam.ExamStatus.DRAFT);
        if (exam.getResultsReleased() == null) exam.setResultsReleased(false);
        try {
            return ResponseEntity.status(201).body(toMap(examService.createExam(exam)));
        } catch (Exception ex) {
            return ResponseEntity.badRequest().body(Map.of("message", String.valueOf(ex.getMessage())));
        }
    }
    @PutMapping("/{id}")
    public ResponseEntity<?> update(HttpServletRequest request, @PathVariable Long id, @RequestBody Map<String, Object> body) {
        User user = access.current(request);
        Exam exam = find(id);
        access.requireExamOwner(user, exam);
        if (examService.hasAttempts(id)) {
            return ResponseEntity.badRequest().body(Map.of("message", "Students have already attempted this exam, so it cannot be edited."));
        }
        if (exam.getStatus() == Exam.ExamStatus.PUBLISHED) {
            return ResponseEntity.badRequest().body(Map.of("message", "Exam is published. Unpublish it before editing."));
        }
        if (body.get("offeringId") != null) {
            CourseOffering offering = offeringRepository.findById(Long.valueOf(body.get("offeringId").toString())).orElse(null);
            if (offering == null) return ResponseEntity.status(404).body(Map.of("message", "Offering not found"));
            access.requireOfferingOwner(user, offering);
            exam.setOffering(offering);
            exam.setCourse(offering.getCourse());
            exam.setTeacher(offering.getTeacher());
        }
        try {
            apply(exam, body);
            examService.validateExam(exam);
        } catch (IllegalArgumentException ex) {
            throw new ResponseStatusException(org.springframework.http.HttpStatus.BAD_REQUEST, ex.getMessage());
        }
        return ResponseEntity.ok(toMap(examRepository.save(exam)));
    }
    @DeleteMapping("/{id}")
    public ResponseEntity<?> delete(HttpServletRequest request, @PathVariable Long id) {
        User user = access.current(request);
        Exam exam = find(id);
        if (user.getRole() == User.Role.ADMIN) access.requireExamUniversity(user, exam);
        else access.requireExamOwner(user, exam);
        try {
            examService.deleteExam(id);
            return ResponseEntity.ok(Map.of("message", "Exam deleted"));
        } catch (Exception ex) {
            return ResponseEntity.badRequest().body(Map.of("message", String.valueOf(ex.getMessage())));
        }
    }
    @PutMapping("/{id}/unpublish")
    public ResponseEntity<?> unpublish(HttpServletRequest request, @PathVariable Long id) {
        User user = access.current(request);
        Exam exam = find(id);
        if (user.getRole() == User.Role.ADMIN) access.requireExamUniversity(user, exam);
        else access.requireExamOwner(user, exam);
        try {
            examService.unpublishExam(id);
            return ResponseEntity.ok(Map.of("message", "Unpublished"));
        } catch (Exception ex) {
            return ResponseEntity.badRequest().body(Map.of("message", String.valueOf(ex.getMessage())));
        }
    }
    @PutMapping("/{id}/publish")
    public ResponseEntity<?> publish(HttpServletRequest request, @PathVariable Long id) {
        User user = access.current(request);
        Exam exam = find(id);
        if (user.getRole() == User.Role.ADMIN) access.requireExamUniversity(user, exam);
        else access.requireExamOwner(user, exam);
        try {
            boolean wasPublished = exam.getStatus() == Exam.ExamStatus.PUBLISHED;
            examService.publishExam(id);
            if (!wasPublished && exam.getOffering() != null) {
                notificationService.notifyOfferingStudents(exam.getOffering().getId(),
                    "New exam published",
                    "A new exam \"" + exam.getTitle() + "\" has been published for your class.",
                    "EXAM_PUBLISHED");
            }
            return ResponseEntity.ok(Map.of("message", "Published"));
        } catch (Exception ex) {
            return ResponseEntity.badRequest().body(Map.of("message", String.valueOf(ex.getMessage())));
        }
    }

    @PutMapping("/{id}/results-release")
    public ResponseEntity<?> releaseResults(HttpServletRequest request, @PathVariable Long id,
                                            @RequestBody Map<String, Object> body) {
        User user = access.current(request);
        Exam exam = find(id);
        if (user.getRole() == User.Role.ADMIN) access.requireExamUniversity(user, exam);
        else access.requireExamOwner(user, exam);
        boolean released = body.get("released") == null || Boolean.parseBoolean(body.get("released").toString());
        boolean wasReleased = exam.isResultsReleasedEffective();
        exam.setResultsReleased(released);
        examRepository.save(exam);
        if (released && !wasReleased) {
            notificationService.notifyAttemptedStudents(exam.getId(),
                "Result released",
                "Your result for \"" + exam.getTitle() + "\" has been released. Open My Results to view it.",
                "RESULT_RELEASED");
        }
        return ResponseEntity.ok(Map.of("message", released ? "Results released to students" : "Results hidden from students",
            "resultsReleased", released));
    }
}
