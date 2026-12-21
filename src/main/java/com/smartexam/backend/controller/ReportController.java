package com.smartexam.backend.controller;
import com.smartexam.backend.entity.*;
import com.smartexam.backend.repository.*;
import com.smartexam.backend.service.AccessService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;
@RestController
@Transactional
@RequestMapping("/api/reports")
@CrossOrigin(origins = "*")
public class ReportController {
    private final ExamRepository exams;
    private final ExamAttemptRepository attempts;
    private final ResultRepository results;
    private final UserRepository users;
    private final CourseOfferingRepository offerings;
    private final DepartmentRepository departments;
    private final ProgramRepository programs;
    private final SectionRepository sections;
    private final StudentRepository students;
    private final AccessService access;
    public ReportController(ExamRepository exams, ExamAttemptRepository attempts, ResultRepository results,
                            UserRepository users, CourseOfferingRepository offerings,
                            DepartmentRepository departments, ProgramRepository programs,
                            SectionRepository sections, StudentRepository students, AccessService access) {
        this.exams = exams;
        this.attempts = attempts;
        this.results = results;
        this.users = users;
        this.offerings = offerings;
        this.departments = departments;
        this.programs = programs;
        this.sections = sections;
        this.students = students;
        this.access = access;
    }
    @GetMapping("/summary")
    public ResponseEntity<?> summary(HttpServletRequest request) {
        User user = access.current(request);
        List<Exam> visibleExams;
        if (user.getRole() == User.Role.ADMIN) visibleExams = exams.findByOffering_Section_Program_Department_University_Id(access.universityId(user));
        else if (user.getRole() == User.Role.TEACHER) visibleExams = exams.findByTeacher_TeacherId(access.teacher(user).getTeacherId());
        else {
            List<Long> ids = access.enrolledOfferingIds(user);
            visibleExams = ids.isEmpty() ? List.of() : exams.findByOffering_IdInAndStatus(ids, Exam.ExamStatus.PUBLISHED);
        }
        Set<Long> examIds = new HashSet<>();
        HashMap<String, Integer> examsByCourse = new HashMap<>();
        HashMap<String, Integer> examsByStatus = new HashMap<>();
        for (Exam exam : visibleExams) {
            examIds.add(exam.getId());
            String course = exam.getCourse() != null ? exam.getCourse().getCourseName() : "Unknown";
            examsByCourse.merge(course, 1, Integer::sum);
            examsByStatus.merge(exam.getStatus() != null ? exam.getStatus().name() : "UNKNOWN", 1, Integer::sum);
        }
        List<ExamAttempt> visibleAttempts = attempts.findAll().stream()
            .filter(a -> examIds.contains(a.getExamId()))
            .filter(a -> user.getRole() != User.Role.STUDENT || a.getRollNo().equals(access.student(user).getRollNo()))
            .toList();
        Set<Long> attemptIds = new HashSet<>();
        TreeMap<String, Integer> attemptsByDate = new TreeMap<>();
        for (ExamAttempt attempt : visibleAttempts) {
            attemptIds.add(attempt.getId());
            String date = attempt.getAttemptEnd() != null ? attempt.getAttemptEnd().toLocalDate().toString() : "Unknown";
            attemptsByDate.merge(date, 1, Integer::sum);
        }
        List<Result> visibleResults = results.findAll().stream().filter(r -> attemptIds.contains(r.getAttemptId())).toList();
        HashMap<String, Integer> resultsByStatus = new HashMap<>();
        BigDecimal percentageSum = BigDecimal.ZERO;
        int evaluated = 0;
        PriorityQueue<Result> top = new PriorityQueue<>(Comparator.comparing(
            (Result r) -> r.getPercentage() == null ? BigDecimal.ZERO : r.getPercentage()).reversed());
        for (Result result : visibleResults) {
            resultsByStatus.merge(result.getPassFailStatus() != null ? result.getPassFailStatus() : "UNKNOWN", 1, Integer::sum);
            if ("EVALUATED".equals(result.getEvaluationStatus()) && result.getPercentage() != null) {
                percentageSum = percentageSum.add(result.getPercentage());
                evaluated++;
                top.offer(result);
            }
        }
        List<Map<String, Object>> topPerformers = new ArrayList<>();
        while (!top.isEmpty() && topPerformers.size() < 5) {
            Result result = top.poll();
            Map<String, Object> m = new LinkedHashMap<>();
            users.findById(result.getUserId()).ifPresent(u -> m.put("studentName", u.getFullName()));
            m.put("percentage", result.getPercentage());
            m.put("grade", result.getGrade());
            m.put("marksObtained", result.getMarksObtained());
            topPerformers.add(m);
        }
        PriorityQueue<Exam> upcomingQueue = new PriorityQueue<>(Comparator.comparing(
            (Exam e) -> e.getStartingTime() == null ? LocalDateTime.MAX : e.getStartingTime()));
        for (Exam exam : visibleExams) {
            if (exam.getStatus() == Exam.ExamStatus.PUBLISHED
                    && (exam.getStartingTime() == null || exam.getStartingTime().isAfter(LocalDateTime.now()))) {
                upcomingQueue.offer(exam);
            }
        }
        List<Map<String, Object>> upcoming = new ArrayList<>();
        while (!upcomingQueue.isEmpty() && upcoming.size() < 5) {
            Exam exam = upcomingQueue.poll();
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", exam.getId());
            m.put("title", exam.getTitle());
            m.put("courseName", exam.getCourse() != null ? exam.getCourse().getCourseName() : null);
            m.put("startingTime", exam.getStartingTime() != null ? exam.getStartingTime().toString() : null);
            m.put("durationMinutes", exam.getDurationMinutes());
            upcoming.add(m);
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("totalExams", visibleExams.size());
        out.put("totalAttempts", visibleAttempts.size());
        out.put("totalResults", visibleResults.size());
        out.put("evaluatedResults", evaluated);
        out.put("averagePercentage", evaluated == 0 ? null
            : percentageSum.divide(BigDecimal.valueOf(evaluated), 2, java.math.RoundingMode.HALF_UP));
        out.put("examsByCourse", examsByCourse);
        out.put("examsByStatus", examsByStatus);
        out.put("resultsByStatus", resultsByStatus);
        out.put("attemptsByDate", attemptsByDate);
        out.put("topPerformers", topPerformers);
        out.put("upcomingExams", upcoming);
        if (user.getRole() == User.Role.ADMIN) {
            out.put("totalUsers", users.countByUniversity_Id(access.universityId(user)));
            out.put("totalOfferings", offerings.countBySection_Program_Department_University_Id(access.universityId(user)));
        }
        return ResponseEntity.ok(out);
    }
    @GetMapping("/hierarchy")
    public ResponseEntity<?> hierarchy(HttpServletRequest request) {
        User user = access.current(request);
        access.requireRole(user, User.Role.ADMIN);
        Long universityId = access.universityId(user);
        List<Department> departmentList = new ArrayList<>(departments.findByUniversity_Id(universityId));
        List<Program> programList = programs.findByDepartment_University_Id(universityId);
        List<Section> sectionList = sections.findByProgram_Department_University_Id(universityId);
        List<Exam> examList = exams.findByOffering_Section_Program_Department_University_Id(universityId);
        Set<Long> sectionIds = new HashSet<>();
        for (Section section : sectionList) sectionIds.add(section.getId());
        Map<Long, Integer> studentsBySection = new HashMap<>();
        for (Student student : students.findAll()) {
            if (student.getSection() != null && sectionIds.contains(student.getSection().getId())) {
                studentsBySection.merge(student.getSection().getId(), 1, Integer::sum);
            }
        }
        Map<Long, List<Exam>> examsBySection = new HashMap<>();
        Set<Long> examIds = new HashSet<>();
        for (Exam exam : examList) {
            examIds.add(exam.getId());
            if (exam.getOffering() != null && exam.getOffering().getSection() != null
                    && exam.getOffering().getSection().getId() != null) {
                examsBySection.computeIfAbsent(exam.getOffering().getSection().getId(), k -> new ArrayList<>()).add(exam);
            }
        }
        Map<Long, List<ExamAttempt>> attemptsByExam = new HashMap<>();
        Set<Long> attemptIds = new HashSet<>();
        for (ExamAttempt attempt : attempts.findAll()) {
            if (examIds.contains(attempt.getExamId())) {
                attemptIds.add(attempt.getId());
                attemptsByExam.computeIfAbsent(attempt.getExamId(), k -> new ArrayList<>()).add(attempt);
            }
        }
        Map<Long, List<Result>> resultsByAttempt = new HashMap<>();
        for (Result result : results.findAll()) {
            if (attemptIds.contains(result.getAttemptId())) {
                resultsByAttempt.computeIfAbsent(result.getAttemptId(), k -> new ArrayList<>()).add(result);
            }
        }
        Map<Long, List<Program>> programsByDepartment = new HashMap<>();
        for (Program program : programList) {
            if (program.getDepartment() != null && program.getDepartment().getId() != null) {
                programsByDepartment.computeIfAbsent(program.getDepartment().getId(), k -> new ArrayList<>()).add(program);
            }
        }
        Map<Long, List<Section>> sectionsByProgram = new HashMap<>();
        for (Section section : sectionList) {
            if (section.getProgram() != null && section.getProgram().getId() != null) {
                sectionsByProgram.computeIfAbsent(section.getProgram().getId(), k -> new ArrayList<>()).add(section);
            }
        }
        departmentList.sort(Comparator
            .comparing(Department::getName, Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER))
            .thenComparing(Department::getId, Comparator.nullsLast(Comparator.<Long>naturalOrder())));
        List<Map<String, Object>> departmentOut = new ArrayList<>();
        for (Department department : departmentList) {
            List<Program> departmentPrograms = new ArrayList<>(
                programsByDepartment.getOrDefault(department.getId(), List.of()));
            departmentPrograms.sort(Comparator
                .comparing(Program::getName, Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER))
                .thenComparing(Program::getId, Comparator.nullsLast(Comparator.<Long>naturalOrder())));
            Stats departmentStats = new Stats();
            List<Map<String, Object>> programOut = new ArrayList<>();
            for (Program program : departmentPrograms) {
                List<Section> programSections = new ArrayList<>(
                    sectionsByProgram.getOrDefault(program.getId(), List.of()));
                programSections.sort(Comparator
                    .comparing(Section::getSectionName, Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER))
                    .thenComparing(Section::getBatchCode, Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER))
                    .thenComparing(Section::getId, Comparator.nullsLast(Comparator.<Long>naturalOrder())));
                Stats programStats = new Stats();
                List<Map<String, Object>> sectionOut = new ArrayList<>();
                for (Section section : programSections) {
                    Stats sectionStats = new Stats();
                    sectionStats.students = studentsBySection.getOrDefault(section.getId(), 0);
                    List<Exam> sectionExams = examsBySection.getOrDefault(section.getId(), List.of());
                    sectionStats.exams = sectionExams.size();
                    for (Exam exam : sectionExams) {
                        List<ExamAttempt> examAttempts = attemptsByExam.getOrDefault(exam.getId(), List.of());
                        sectionStats.attempts += examAttempts.size();
                        for (ExamAttempt attempt : examAttempts) {
                            for (Result result : resultsByAttempt.getOrDefault(attempt.getId(), List.of())) {
                                sectionStats.addResult(result);
                            }
                        }
                    }
                    programStats.merge(sectionStats);
                    Map<String, Object> sectionMap = new LinkedHashMap<>();
                    sectionMap.put("id", section.getId());
                    sectionMap.put("name", section.getSectionName());
                    sectionMap.put("batchCode", section.getBatchCode());
                    sectionMap.put("currentSemester", section.getCurrentSemester());
                    sectionStats.putInto(sectionMap, users);
                    sectionOut.add(sectionMap);
                }
                departmentStats.merge(programStats);
                Map<String, Object> programMap = new LinkedHashMap<>();
                programMap.put("id", program.getId());
                programMap.put("name", program.getName());
                programMap.put("code", program.getCode());
                programStats.putInto(programMap, users);
                programMap.put("sections", sectionOut);
                programOut.add(programMap);
            }
            Map<String, Object> departmentMap = new LinkedHashMap<>();
            departmentMap.put("id", department.getId());
            departmentMap.put("name", department.getName());
            departmentMap.put("code", department.getCode());
            departmentStats.putInto(departmentMap, users);
            departmentMap.put("programs", programOut);
            departmentOut.add(departmentMap);
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("departments", departmentOut);
        return ResponseEntity.ok(out);
    }
    private static class Stats {
        private int students;
        private int exams;
        private int attempts;
        private int evaluated;
        private int pending;
        private int passed;
        private int failed;
        private int percentageCount;
        private BigDecimal percentageSum = BigDecimal.ZERO;
        private Result topResult;
        private void addResult(Result result) {
            if ("EVALUATED".equals(result.getEvaluationStatus())) {
                evaluated++;
                if ("PASS".equals(result.getPassFailStatus())) passed++;
                else if ("FAIL".equals(result.getPassFailStatus())) failed++;
                if (result.getPercentage() != null) {
                    percentageSum = percentageSum.add(result.getPercentage());
                    percentageCount++;
                    if (topResult == null
                            || result.getPercentage().compareTo(topResult.getPercentage()) > 0) {
                        topResult = result;
                    }
                }
            } else if ("PENDING".equals(result.getEvaluationStatus())) {
                pending++;
            }
        }
        private void merge(Stats other) {
            students += other.students;
            exams += other.exams;
            attempts += other.attempts;
            evaluated += other.evaluated;
            pending += other.pending;
            passed += other.passed;
            failed += other.failed;
            percentageCount += other.percentageCount;
            percentageSum = percentageSum.add(other.percentageSum);
            if (other.topResult != null && (topResult == null
                    || other.topResult.getPercentage().compareTo(topResult.getPercentage()) > 0)) {
                topResult = other.topResult;
            }
        }
        private BigDecimal averagePercentage() {
            return percentageCount == 0 ? null
                : percentageSum.divide(BigDecimal.valueOf(percentageCount), 2,
                    java.math.RoundingMode.HALF_UP);
        }
        private BigDecimal passRate() {
            return evaluated == 0 ? null
                : BigDecimal.valueOf(passed).multiply(BigDecimal.valueOf(100))
                    .divide(BigDecimal.valueOf(evaluated), 2, java.math.RoundingMode.HALF_UP);
        }
        private void putInto(Map<String, Object> map, UserRepository users) {
            map.put("students", students);
            map.put("exams", exams);
            map.put("attempts", attempts);
            map.put("evaluated", evaluated);
            map.put("pending", pending);
            map.put("passed", passed);
            map.put("failed", failed);
            map.put("averagePercentage", averagePercentage());
            map.put("passRate", passRate());
            if (topResult == null) {
                map.put("topPerformer", null);
            } else {
                Map<String, Object> top = new LinkedHashMap<>();
                String studentName = null;
                if (topResult.getUserId() != null) {
                    studentName = users.findById(topResult.getUserId())
                        .map(User::getFullName).orElse(null);
                }
                top.put("studentName", studentName);
                top.put("percentage", topResult.getPercentage()
                    .setScale(2, java.math.RoundingMode.HALF_UP));
                map.put("topPerformer", top);
            }
        }
    }
}
