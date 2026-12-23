package com.smartexam.backend.controller;
import com.smartexam.backend.entity.*;
import com.smartexam.backend.repository.*;
import com.smartexam.backend.service.AccessService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;
@RestController
@Transactional
@RequestMapping("/api/analytics")
@CrossOrigin(origins = "*")
public class AnalyticsController {
    private final ResultRepository results;
    private final ExamAttemptRepository attempts;
    private final ExamRepository exams;
    private final QuestionAttemptRepository questionAttempts;
    private final QuestionRepository questions;
    private final CourseOfferingRepository offerings;
    private final StudentRepository students;
    private final AccessService access;
    public AnalyticsController(ResultRepository results, ExamAttemptRepository attempts, ExamRepository exams,
                               QuestionAttemptRepository questionAttempts, QuestionRepository questions,
                               CourseOfferingRepository offerings, StudentRepository students, AccessService access) {
        this.results = results;
        this.attempts = attempts;
        this.exams = exams;
        this.questionAttempts = questionAttempts;
        this.questions = questions;
        this.offerings = offerings;
        this.students = students;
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
    private Course courseOf(Exam exam) {
        if (exam == null) return null;
        if (exam.getOffering() != null && exam.getOffering().getCourse() != null) return exam.getOffering().getCourse();
        return exam.getCourse();
    }
    private String courseName(Exam exam) {
        Course course = courseOf(exam);
        if (course != null && course.getCourseName() != null) return course.getCourseName();
        return exam != null && exam.getSubject() != null ? exam.getSubject() : "Unknown Course";
    }
    private boolean released(Exam exam) {
        return exam == null || !Boolean.FALSE.equals(exam.getResultsReleased());
    }
    @GetMapping("/student/me")
    public ResponseEntity<?> studentMe(HttpServletRequest request) {
        User user = access.current(request);
        access.requireRole(user, User.Role.STUDENT);
        Long universityId = access.universityId(user);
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
        visible.sort((x, y) -> {
            ExamAttempt ax = attemptById.get(x.getAttemptId());
            ExamAttempt ay = attemptById.get(y.getAttemptId());
            if (ax == null || ax.getAttemptEnd() == null) return 1;
            if (ay == null || ay.getAttemptEnd() == null) return -1;
            return ay.getAttemptEnd().compareTo(ax.getAttemptEnd());
        });
        List<BigDecimal> percentages = visible.stream().map(Result::getPercentage).toList();
        Map<String, List<BigDecimal>> byCourse = new LinkedHashMap<>();
        for (Result r : visible) {
            Exam e = examById.get(attemptById.get(r.getAttemptId()).getExamId());
            byCourse.computeIfAbsent(courseName(e), k -> new ArrayList<>()).add(r.getPercentage());
        }
        Map<String, BigDecimal> classAverageByCourse = classAverages(universityId);
        List<Map<String, Object>> courseAverages = new ArrayList<>();
        List<Map<String, Object>> weakAreas = new ArrayList<>();
        String bestCourse = null;
        String worstCourse = null;
        BigDecimal bestValue = null;
        BigDecimal worstValue = null;
        for (Map.Entry<String, List<BigDecimal>> entry : byCourse.entrySet()) {
            BigDecimal avg = average(entry.getValue());
            BigDecimal classAvg = classAverageByCourse.getOrDefault(entry.getKey(), BigDecimal.ZERO.setScale(1));
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("courseName", entry.getKey());
            m.put("averagePercentage", avg);
            m.put("classAveragePercentage", classAvg);
            m.put("examsAttempted", entry.getValue().size());
            courseAverages.add(m);
            if (bestValue == null || avg.compareTo(bestValue) > 0) { bestValue = avg; bestCourse = entry.getKey(); }
            if (worstValue == null || avg.compareTo(worstValue) < 0) { worstValue = avg; worstCourse = entry.getKey(); }
            if (avg.compareTo(BigDecimal.valueOf(50)) < 0 || avg.compareTo(classAvg) < 0) {
                Map<String, Object> w = new LinkedHashMap<>();
                w.put("courseName", entry.getKey());
                w.put("averagePercentage", avg);
                w.put("classAveragePercentage", classAvg);
                w.put("reason", avg.compareTo(BigDecimal.valueOf(50)) < 0
                        ? "Average is below 50 percent" : "Average is below the class average");
                weakAreas.add(w);
            }
        }
        courseAverages.sort((x, y) -> ((BigDecimal) y.get("averagePercentage")).compareTo((BigDecimal) x.get("averagePercentage")));
        List<Map<String, Object>> trend = new ArrayList<>();
        for (Result r : visible.stream().limit(10).toList()) {
            ExamAttempt a = attemptById.get(r.getAttemptId());
            Exam e = examById.get(a.getExamId());
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("examTitle", e.getTitle());
            m.put("courseName", courseName(e));
            m.put("date", a.getAttemptEnd() != null ? a.getAttemptEnd().toString() : null);
            m.put("percentage", round1(r.getPercentage()));
            m.put("marksObtained", r.getMarksObtained());
            m.put("totalMarks", e.getTotalMarks());
            trend.add(m);
        }
        List<Map<String, Object>> typePerformance = questionTypePerformance(visible);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("totalExamsAttempted", visible.size());
        out.put("averagePercentage", average(percentages));
        out.put("bestCourse", bestCourse);
        out.put("bestCourseAverage", bestValue == null ? BigDecimal.ZERO.setScale(1) : bestValue);
        out.put("worstCourse", worstCourse);
        out.put("worstCourseAverage", worstValue == null ? BigDecimal.ZERO.setScale(1) : worstValue);
        out.put("courseAverages", courseAverages);
        out.put("weakAreas", weakAreas);
        out.put("weakAreaRule", "A course is a weak area when the student average is below 50 percent or below the class average for that course.");
        out.put("recentTrend", trend);
        out.put("questionTypePerformance", typePerformance);
        return ResponseEntity.ok(out);
    }
    private Map<String, BigDecimal> classAverages(Long universityId) {
        Map<String, List<BigDecimal>> grouped = new HashMap<>();
        List<Result> all = results.findAll();
        Map<Long, ExamAttempt> attemptById = new HashMap<>();
        for (ExamAttempt a : attempts.findAll()) attemptById.put(a.getId(), a);
        Map<Long, Exam> examById = new HashMap<>();
        for (Exam e : exams.findAll()) examById.put(e.getId(), e);
        for (Result r : all) {
            ExamAttempt a = attemptById.get(r.getAttemptId());
            Exam e = a == null ? null : examById.get(a.getExamId());
            if (e == null || !released(e)) continue;
            Long examUniversityId = access.examUniversityId(e);
            if (universityId == null || !universityId.equals(examUniversityId)) continue;
            grouped.computeIfAbsent(courseName(e), k -> new ArrayList<>()).add(r.getPercentage());
        }
        Map<String, BigDecimal> averages = new HashMap<>();
        for (Map.Entry<String, List<BigDecimal>> entry : grouped.entrySet()) {
            averages.put(entry.getKey(), average(entry.getValue()));
        }
        return averages;
    }
    private List<Map<String, Object>> questionTypePerformance(List<Result> visible) {
        Map<String, BigDecimal[]> totals = new LinkedHashMap<>();
        for (Question.QuestionType type : Question.QuestionType.values()) {
            totals.put(type.name(), new BigDecimal[]{BigDecimal.ZERO, BigDecimal.ZERO});
        }
        if (!visible.isEmpty()) {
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
                BigDecimal obtained = qa.getAwardedMarks() == null ? BigDecimal.ZERO : qa.getAwardedMarks();
                BigDecimal total = qa.getQuestionMarks() == null ? BigDecimal.ZERO : qa.getQuestionMarks();
                pair[0] = pair[0].add(obtained);
                pair[1] = pair[1].add(total);
            }
        }
        List<Map<String, Object>> out = new ArrayList<>();
        for (Map.Entry<String, BigDecimal[]> entry : totals.entrySet()) {
            BigDecimal obtained = entry.getValue()[0];
            BigDecimal total = entry.getValue()[1];
            BigDecimal percentage = total.compareTo(BigDecimal.ZERO) == 0
                    ? BigDecimal.ZERO.setScale(1)
                    : round1(obtained.multiply(BigDecimal.valueOf(100)).divide(total, 4, RoundingMode.HALF_UP));
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("questionType", entry.getKey());
            m.put("obtainedMarks", obtained);
            m.put("totalMarks", total);
            m.put("percentage", percentage);
            out.add(m);
        }
        return out;
    }
    @GetMapping("/teacher/overview")
    public ResponseEntity<?> teacherOverview(HttpServletRequest request) {
        User user = access.current(request);
        access.requireRole(user, User.Role.TEACHER, User.Role.ADMIN);
        Long universityId = access.universityId(user);
        List<CourseOffering> scopedOfferings;
        if (user.getRole() == User.Role.ADMIN) {
            scopedOfferings = offerings.findBySection_Program_Department_University_Id(universityId);
        } else {
            Teacher teacher = access.teacher(user);
            scopedOfferings = teacher == null ? List.of() : offerings.findByTeacher_TeacherId(teacher.getTeacherId());
        }
        List<Long> offeringIds = scopedOfferings.stream().map(CourseOffering::getId).toList();
        List<Exam> scopedExams = offeringIds.isEmpty() ? List.of() : exams.findByOffering_IdIn(offeringIds);
        List<Long> examIds = scopedExams.stream().map(Exam::getId).toList();
        List<ExamAttempt> scopedAttempts = examIds.isEmpty() ? List.of() : attempts.findByExamIdIn(examIds);
        Map<Long, ExamAttempt> attemptById = new HashMap<>();
        for (ExamAttempt a : scopedAttempts) attemptById.put(a.getId(), a);
        List<Result> scopedResults = scopedAttempts.isEmpty() ? List.of()
                : results.findByAttemptIdIn(scopedAttempts.stream().map(ExamAttempt::getId).toList());
        Map<Long, Exam> examById = new HashMap<>();
        for (Exam e : scopedExams) examById.put(e.getId(), e);
        Map<Long, CourseOffering> offeringById = new HashMap<>();
        for (CourseOffering o : scopedOfferings) offeringById.put(o.getId(), o);
        Map<String, List<BigDecimal>> byCourseSection = new LinkedHashMap<>();
        Map<String, Integer> attemptsByCourseSection = new HashMap<>();
        Map<Long, List<BigDecimal>> byExam = new HashMap<>();
        Map<Integer, List<BigDecimal>> byStudent = new HashMap<>();
        for (Result r : scopedResults) {
            ExamAttempt a = attemptById.get(r.getAttemptId());
            Exam e = a == null ? null : examById.get(a.getExamId());
            if (e == null) continue;
            CourseOffering offering = e.getOffering() == null ? null : offeringById.get(e.getOffering().getId());
            String sectionLabel = offering != null && offering.getSection() != null
                    ? sectionLabel(offering.getSection()) : "No Section";
            String key = courseName(e) + " - " + sectionLabel;
            byCourseSection.computeIfAbsent(key, k -> new ArrayList<>()).add(r.getPercentage());
            attemptsByCourseSection.merge(key, 1, Integer::sum);
            byExam.computeIfAbsent(e.getId(), k -> new ArrayList<>()).add(r.getPercentage());
            if (a.getRollNo() != null) {
                byStudent.computeIfAbsent(a.getRollNo(), k -> new ArrayList<>()).add(r.getPercentage());
            }
        }
        List<Map<String, Object>> courseSectionAverages = new ArrayList<>();
        for (Map.Entry<String, List<BigDecimal>> entry : byCourseSection.entrySet()) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("courseSection", entry.getKey());
            m.put("averagePercentage", average(entry.getValue()));
            m.put("attemptCount", attemptsByCourseSection.getOrDefault(entry.getKey(), 0));
            courseSectionAverages.add(m);
        }
        courseSectionAverages.sort((x, y) -> ((BigDecimal) y.get("averagePercentage")).compareTo((BigDecimal) x.get("averagePercentage")));
        List<Map<String, Object>> examAverages = new ArrayList<>();
        for (Exam e : scopedExams) {
            List<BigDecimal> values = byExam.getOrDefault(e.getId(), List.of());
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("examId", e.getId());
            m.put("examTitle", e.getTitle());
            m.put("courseName", courseName(e));
            m.put("averagePercentage", average(values));
            m.put("attemptCount", values.size());
            examAverages.add(m);
        }
        Map<Integer, Student> studentByRollNo = new HashMap<>();
        for (Student s : students.findAll()) studentByRollNo.put(s.getRollNo(), s);
        List<Map<String, Object>> studentAverages = new ArrayList<>();
        for (Map.Entry<Integer, List<BigDecimal>> entry : byStudent.entrySet()) {
            Student s = studentByRollNo.get(entry.getKey());
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("studentName", s != null && s.getUser() != null ? s.getUser().getFullName() : "Roll No " + entry.getKey());
            m.put("registrationNo", s != null ? s.getRegistrationNo() : null);
            m.put("averagePercentage", average(entry.getValue()));
            m.put("examsAttempted", entry.getValue().size());
            studentAverages.add(m);
        }
        studentAverages.sort((x, y) -> ((BigDecimal) y.get("averagePercentage")).compareTo((BigDecimal) x.get("averagePercentage")));
        List<Map<String, Object>> topStudents = studentAverages.stream().limit(5).toList();
        List<Map<String, Object>> bottomStudents = new ArrayList<>(studentAverages);
        Collections.reverse(bottomStudents);
        bottomStudents = bottomStudents.stream().limit(5).toList();
        List<BigDecimal> allPercentages = scopedResults.stream().map(Result::getPercentage).toList();
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("scope", user.getRole() == User.Role.ADMIN ? "UNIVERSITY" : "TEACHER_OFFERINGS");
        out.put("totalExams", scopedExams.size());
        out.put("totalAttempts", scopedResults.size());
        out.put("overallAveragePercentage", average(allPercentages));
        out.put("courseSectionAverages", courseSectionAverages);
        out.put("examAverages", examAverages);
        out.put("topStudents", topStudents);
        out.put("bottomStudents", bottomStudents);
        return ResponseEntity.ok(out);
    }
    private String sectionLabel(Section section) {
        String batch = section.getBatchCode() == null ? "" : section.getBatchCode();
        String name = section.getSectionName() == null ? "" : section.getSectionName();
        String label = (batch + " " + name).trim();
        return label.isEmpty() ? "Section" : label;
    }
}
