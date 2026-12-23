package com.smartexam.backend.controller;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.smartexam.backend.entity.*;
import com.smartexam.backend.repository.*;
import com.smartexam.backend.service.AccessService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
@RestController
@Transactional
@RequestMapping("/api/ai-feedback")
@CrossOrigin(origins = "*")
public class AiFeedbackController {
    private final ResultRepository results;
    private final ExamAttemptRepository attempts;
    private final ExamRepository exams;
    private final QuestionAttemptRepository questionAttempts;
    private final QuestionRepository questions;
    private final CourseOfferingRepository offerings;
    private final AccessService access;
    private final ObjectMapper mapper = new ObjectMapper();
    private final ConcurrentHashMap<Long, Long> lastRequestAt = new ConcurrentHashMap<>();
    @Value("${groq.api.key:${GROQ_API_KEY:}}")
    private String apiKey;
    @Value("${groq.model:openai/gpt-oss-120b}")
    private String model;
    public AiFeedbackController(ResultRepository results, ExamAttemptRepository attempts, ExamRepository exams,
                                QuestionAttemptRepository questionAttempts, QuestionRepository questions,
                                CourseOfferingRepository offerings, AccessService access) {
        this.results = results;
        this.attempts = attempts;
        this.exams = exams;
        this.questionAttempts = questionAttempts;
        this.questions = questions;
        this.offerings = offerings;
        this.access = access;
    }
    private BigDecimal round1(BigDecimal value) {
        return value == null ? BigDecimal.ZERO.setScale(1) : value.setScale(1, RoundingMode.HALF_UP);
    }
    private BigDecimal average(List<BigDecimal> values) {
        if (values.isEmpty()) return BigDecimal.ZERO.setScale(1);
        BigDecimal sum = BigDecimal.ZERO;
        for (BigDecimal v : values) sum = sum.add(v == null ? BigDecimal.ZERO : v);
        return round1(sum.divide(BigDecimal.valueOf(values.size()), 4, RoundingMode.HALF_UP));
    }
    private String courseName(Exam exam) {
        if (exam != null && exam.getOffering() != null && exam.getOffering().getCourse() != null
                && exam.getOffering().getCourse().getCourseName() != null) {
            return exam.getOffering().getCourse().getCourseName();
        }
        if (exam != null && exam.getCourse() != null && exam.getCourse().getCourseName() != null) {
            return exam.getCourse().getCourseName();
        }
        return exam != null && exam.getSubject() != null ? exam.getSubject() : "Unknown Course";
    }
    private boolean released(Exam exam) {
        return exam == null || !Boolean.FALSE.equals(exam.getResultsReleased());
    }
    private ResponseEntity<?> cooldown(User user) {
        long now = System.currentTimeMillis();
        Long last = lastRequestAt.get(user.getId());
        if (last != null && now - last < 60000) {
            long waitSeconds = (60000 - (now - last) + 999) / 1000;
            return ResponseEntity.status(429).body(Map.of("message",
                    "Please wait " + waitSeconds + " seconds before requesting AI feedback again."));
        }
        lastRequestAt.put(user.getId(), now);
        return null;
    }
    private String callGroq(String systemPrompt, String userPrompt) throws Exception {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("model", model);
        payload.put("messages", List.of(
                Map.of("role", "system", "content", systemPrompt),
                Map.of("role", "user", "content", userPrompt)));
        payload.put("temperature", 0.3);
        payload.put("max_completion_tokens", 1200);
        if (model != null && model.toLowerCase().contains("gpt-oss")) {
            payload.put("reasoning_effort", "low");
            payload.put("include_reasoning", false);
        }
        HttpRequest httpRequest = HttpRequest.newBuilder()
                .uri(URI.create("https://api.groq.com/openai/v1/chat/completions"))
                .timeout(Duration.ofSeconds(90))
                .header("Content-Type", "application/json")
                .header("Authorization", "Bearer " + apiKey.trim())
                .POST(HttpRequest.BodyPublishers.ofString(mapper.writeValueAsString(payload)))
                .build();
        HttpResponse<String> response = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(20))
                .build()
                .send(httpRequest, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() == 401 || response.statusCode() == 403) {
            throw new IllegalStateException("Groq API key was rejected. Check the key in application.properties and restart the backend.");
        }
        if (response.statusCode() == 429) {
            throw new IllegalStateException("Groq rate limit reached. Wait a minute and try again.");
        }
        if (response.statusCode() == 400) {
            throw new IllegalStateException("Groq rejected the request. Check that groq.model in application.properties is a valid Groq model name.");
        }
        if (response.statusCode() != 200) {
            throw new IllegalStateException("Groq API failed with status " + response.statusCode() + ". Try again in a moment.");
        }
        JsonNode root = mapper.readTree(response.body());
        String content = root.path("choices").path(0).path("message").path("content").asText("").trim();
        if (content.isEmpty()) throw new IllegalStateException("AI returned empty feedback. Try again in a moment.");
        return content;
    }
    private ResponseEntity<?> groqMissing() {
        if (apiKey == null || apiKey.isBlank()) {
            return ResponseEntity.status(503).body(Map.of("message",
                    "Groq API key is not set on the backend. Set groq.api.key in application.properties and restart the backend."));
        }
        return null;
    }
    @PostMapping("/student/me")
    public ResponseEntity<?> studentFeedback(HttpServletRequest request) {
        User user = access.current(request);
        access.requireRole(user, User.Role.STUDENT);
        List<Result> myResults = results.findByUserId(user.getId());
        Map<Long, ExamAttempt> attemptById = new HashMap<>();
        if (!myResults.isEmpty()) {
            List<Long> attemptIds = myResults.stream().map(Result::getAttemptId).toList();
            for (ExamAttempt a : attempts.findAllById(attemptIds)) attemptById.put(a.getId(), a);
        }
        Map<Long, Exam> examById = new HashMap<>();
        List<Long> examIds = attemptById.values().stream().map(ExamAttempt::getExamId).distinct().toList();
        if (!examIds.isEmpty()) {
            for (Exam e : exams.findAllById(examIds)) examById.put(e.getId(), e);
        }
        List<Result> visible = new ArrayList<>();
        for (Result r : myResults) {
            ExamAttempt a = attemptById.get(r.getAttemptId());
            Exam e = a == null ? null : examById.get(a.getExamId());
            if (e != null && released(e)) visible.add(r);
        }
        if (visible.isEmpty()) {
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("feedback", "You have no released exam results yet. Attempt an exam and wait for your teacher to release the result, then request AI feedback again.");
            out.put("generatedAt", LocalDateTime.now().toString());
            out.put("basedOnExams", 0);
            return ResponseEntity.ok(out);
        }
        ResponseEntity<?> missing = groqMissing();
        if (missing != null) return missing;
        ResponseEntity<?> wait = cooldown(user);
        if (wait != null) return wait;
        Map<String, List<BigDecimal>> byCourse = new LinkedHashMap<>();
        for (Result r : visible) {
            Exam e = examById.get(attemptById.get(r.getAttemptId()).getExamId());
            byCourse.computeIfAbsent(courseName(e), k -> new ArrayList<>()).add(r.getPercentage());
        }
        StringBuilder summary = new StringBuilder();
        summary.append("Exams attempted with released results: ").append(visible.size()).append("\n");
        summary.append("Overall average percentage: ")
                .append(average(visible.stream().map(Result::getPercentage).toList())).append("\n");
        summary.append("Course averages:\n");
        List<String> weak = new ArrayList<>();
        for (Map.Entry<String, List<BigDecimal>> entry : byCourse.entrySet()) {
            BigDecimal avg = average(entry.getValue());
            summary.append("- ").append(entry.getKey()).append(": ").append(avg)
                    .append(" percent across ").append(entry.getValue().size()).append(" exam(s)\n");
            if (avg.compareTo(BigDecimal.valueOf(50)) < 0) weak.add(entry.getKey());
        }
        summary.append("Weak courses below 50 percent: ")
                .append(weak.isEmpty() ? "none" : String.join(", ", weak)).append("\n");
        summary.append("Question type performance:\n");
        Map<String, BigDecimal[]> totals = new LinkedHashMap<>();
        for (Question.QuestionType type : Question.QuestionType.values()) {
            totals.put(type.name(), new BigDecimal[]{BigDecimal.ZERO, BigDecimal.ZERO});
        }
        List<Long> attemptIds = visible.stream().map(Result::getAttemptId).toList();
        List<QuestionAttempt> qas = questionAttempts.findByAttemptIdIn(attemptIds);
        Set<Long> questionIds = new HashSet<>();
        for (QuestionAttempt qa : qas) questionIds.add(qa.getQuestionId());
        Map<Long, Question> questionById = new HashMap<>();
        if (!questionIds.isEmpty()) {
            for (Question q : questions.findAllById(questionIds)) questionById.put(q.getId(), q);
        }
        for (QuestionAttempt qa : qas) {
            Question q = questionById.get(qa.getQuestionId());
            if (q == null || q.getQuestionType() == null) continue;
            BigDecimal[] pair = totals.get(q.getQuestionType().name());
            pair[0] = pair[0].add(qa.getAwardedMarks() == null ? BigDecimal.ZERO : qa.getAwardedMarks());
            pair[1] = pair[1].add(qa.getQuestionMarks() == null ? BigDecimal.ZERO : qa.getQuestionMarks());
        }
        for (Map.Entry<String, BigDecimal[]> entry : totals.entrySet()) {
            BigDecimal obtained = entry.getValue()[0];
            BigDecimal total = entry.getValue()[1];
            if (total.compareTo(BigDecimal.ZERO) == 0) continue;
            BigDecimal pct = round1(obtained.multiply(BigDecimal.valueOf(100))
                    .divide(total, 4, RoundingMode.HALF_UP));
            summary.append("- ").append(entry.getKey()).append(": ").append(pct)
                    .append(" percent (").append(round1(obtained)).append(" of ")
                    .append(round1(total)).append(" marks)\n");
        }
        String systemPrompt = "You are a friendly university teacher giving short, honest feedback to one student. "
                + "Use simple English. Use only the numbers provided; never invent marks, courses, or results. "
                + "Reply with exactly these four headings, each on its own line: Strengths, Weak Areas, What To Study Next, Encouragement. "
                + "Under What To Study Next give 3 to 5 concrete numbered study steps. Keep the whole reply under 250 words. No markdown symbols.";
        try {
            String feedback = callGroq(systemPrompt, "Student performance summary:\n" + summary);
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("feedback", feedback);
            out.put("generatedAt", LocalDateTime.now().toString());
            out.put("basedOnExams", visible.size());
            return ResponseEntity.ok(out);
        } catch (Exception ex) {
            return ResponseEntity.status(502).body(Map.of("message",
                    ex.getMessage() == null ? "AI feedback failed. Try again in a moment." : ex.getMessage()));
        }
    }
    @PostMapping("/teacher/section-summary")
    public ResponseEntity<?> teacherSectionSummary(HttpServletRequest request,
                                                  @RequestParam Long offeringId) {
        User user = access.current(request);
        access.requireRole(user, User.Role.TEACHER, User.Role.ADMIN);
        CourseOffering offering = offerings.findById(offeringId).orElse(null);
        if (offering == null) {
            return ResponseEntity.status(404).body(Map.of("message", "Course offering not found"));
        }
        access.requireOffering(user, offering);
        if (user.getRole() == User.Role.TEACHER) {
            Teacher teacher = access.teacher(user);
            if (teacher == null || offering.getTeacher() == null
                    || !teacher.getTeacherId().equals(offering.getTeacher().getTeacherId())) {
                return ResponseEntity.status(403).body(Map.of("message", "This offering belongs to another teacher"));
            }
        }
        List<Exam> offeringExams = exams.findByOffering_Id(offeringId).stream()
                .filter(this::released).toList();
        if (offeringExams.isEmpty()) {
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("feedback", "This offering has no exams with released results yet, so there is nothing to summarise.");
            out.put("generatedAt", LocalDateTime.now().toString());
            out.put("basedOnExams", 0);
            return ResponseEntity.ok(out);
        }
        ResponseEntity<?> missing = groqMissing();
        if (missing != null) return missing;
        ResponseEntity<?> wait = cooldown(user);
        if (wait != null) return wait;
        List<Long> examIds = offeringExams.stream().map(Exam::getId).toList();
        List<ExamAttempt> offeringAttempts = attempts.findByExamIdIn(examIds);
        List<Long> attemptIds = offeringAttempts.stream().map(ExamAttempt::getId).toList();
        List<Result> offeringResults = attemptIds.isEmpty() ? List.of() : results.findByAttemptIdIn(attemptIds);
        if (offeringResults.isEmpty()) {
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("feedback", "No student attempts with released results exist for this offering yet.");
            out.put("generatedAt", LocalDateTime.now().toString());
            out.put("basedOnExams", offeringExams.size());
            return ResponseEntity.ok(out);
        }
        Map<Long, Exam> examById = new HashMap<>();
        for (Exam e : offeringExams) examById.put(e.getId(), e);
        Map<Long, ExamAttempt> attemptById = new HashMap<>();
        for (ExamAttempt a : offeringAttempts) attemptById.put(a.getId(), a);
        Map<String, List<BigDecimal>> byExam = new LinkedHashMap<>();
        Set<Long> studentIds = new HashSet<>();
        int belowFifty = 0;
        for (Result r : offeringResults) {
            ExamAttempt a = attemptById.get(r.getAttemptId());
            Exam e = a == null ? null : examById.get(a.getExamId());
            if (e == null) continue;
            byExam.computeIfAbsent(e.getTitle(), k -> new ArrayList<>()).add(r.getPercentage());
            if (r.getUserId() != null) studentIds.add(r.getUserId());
            if (r.getPercentage() != null && r.getPercentage().compareTo(BigDecimal.valueOf(50)) < 0) belowFifty++;
        }
        StringBuilder summary = new StringBuilder();
        summary.append("Course: ").append(courseName(offeringExams.get(0))).append("\n");
        summary.append("Exams with released results: ").append(offeringExams.size()).append("\n");
        summary.append("Students with results: ").append(studentIds.size()).append("\n");
        summary.append("Total attempts: ").append(offeringResults.size()).append("\n");
        summary.append("Class average percentage: ")
                .append(average(offeringResults.stream().map(Result::getPercentage).toList())).append("\n");
        summary.append("Attempts below 50 percent: ").append(belowFifty).append("\n");
        summary.append("Exam averages:\n");
        for (Map.Entry<String, List<BigDecimal>> entry : byExam.entrySet()) {
            summary.append("- ").append(entry.getKey()).append(": ")
                    .append(average(entry.getValue())).append(" percent across ")
                    .append(entry.getValue().size()).append(" attempt(s)\n");
        }
        String systemPrompt = "You are helping a university teacher understand one class section. "
                + "Use simple English. Use only the numbers provided; never invent marks or students. "
                + "Reply with exactly these four headings, each on its own line: Class Strengths, Areas Needing Attention, "
                + "Suggested Teaching Actions, Encouragement. Under Suggested Teaching Actions give 3 to 5 concrete numbered steps. "
                + "Keep the whole reply under 250 words. No markdown symbols.";
        try {
            String feedback = callGroq(systemPrompt, "Class performance summary:\n" + summary);
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("feedback", feedback);
            out.put("generatedAt", LocalDateTime.now().toString());
            out.put("basedOnExams", offeringExams.size());
            return ResponseEntity.ok(out);
        } catch (Exception ex) {
            return ResponseEntity.status(502).body(Map.of("message",
                    ex.getMessage() == null ? "AI summary failed. Try again in a moment." : ex.getMessage()));
        }
    }
}
