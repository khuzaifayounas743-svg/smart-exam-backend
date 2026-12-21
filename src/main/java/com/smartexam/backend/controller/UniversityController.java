package com.smartexam.backend.controller;
import com.smartexam.backend.entity.*;
import com.smartexam.backend.repository.*;
import com.smartexam.backend.service.AccessService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDate;
import java.util.*;
@RestController
@Transactional
@RequestMapping("/api/university")
@CrossOrigin(origins = "*")
public class UniversityController {
    private final DepartmentRepository departments;
    private final ProgramRepository programs;
    private final AcademicTermRepository terms;
    private final SectionRepository sections;
    private final CourseOfferingRepository offerings;
    private final EnrollmentRepository enrollments;
    private final CourseRepository courses;
    private final TeacherRepository teachers;
    private final StudentRepository students;
    private final ExamRepository exams;
    private final ExamMaterialRepository materials;
    private final ExamAttemptRepository attempts;
    private final AccessService access;
    public UniversityController(DepartmentRepository departments, ProgramRepository programs, AcademicTermRepository terms,
                                SectionRepository sections, CourseOfferingRepository offerings, EnrollmentRepository enrollments,
                                CourseRepository courses, TeacherRepository teachers, StudentRepository students,
                                ExamRepository exams, ExamMaterialRepository materials, ExamAttemptRepository attempts, AccessService access) {
        this.departments = departments;
        this.programs = programs;
        this.terms = terms;
        this.sections = sections;
        this.offerings = offerings;
        this.enrollments = enrollments;
        this.courses = courses;
        this.teachers = teachers;
        this.students = students;
        this.exams = exams;
        this.materials = materials;
        this.attempts = attempts;
        this.access = access;
    }
    private String str(Map<String, Object> b, String k) {
        Object v = b.get(k);
        return v == null || v.toString().isBlank() ? null : v.toString().trim();
    }
    private Long lng(Map<String, Object> b, String k) {
        Object v = b.get(k);
        return v == null || v.toString().isBlank() ? null : Long.valueOf(v.toString());
    }
    private Integer integer(Map<String, Object> b, String k) {
        Object v = b.get(k);
        return v == null || v.toString().isBlank() ? null : Integer.valueOf(v.toString());
    }
    private User admin(HttpServletRequest r) {
        User user = access.current(r);
        access.requireRole(user, User.Role.ADMIN);
        access.universityId(user);
        return user;
    }
    private ResponseEntity<?> bad(String m) { return ResponseEntity.badRequest().body(Map.of("message", m)); }
    private boolean validStatus(String status) {
        return status == null || "ACTIVE".equals(status) || "INACTIVE".equals(status);
    }
    private Map<String, Object> deptMap(Department d) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", d.getId()); m.put("code", d.getCode()); m.put("name", d.getName()); m.put("status", d.getStatus());
        m.put("universityId", d.getUniversity() != null ? d.getUniversity().getId() : null);
        return m;
    }
    private Map<String, Object> programMap(Program p) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", p.getId()); m.put("code", p.getCode()); m.put("name", p.getName());
        m.put("durationSemesters", p.getDurationSemesters()); m.put("status", p.getStatus());
        m.put("departmentId", p.getDepartment() != null ? p.getDepartment().getId() : null);
        m.put("departmentName", p.getDepartment() != null ? p.getDepartment().getName() : null);
        return m;
    }
    private Map<String, Object> termMap(AcademicTerm t) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", t.getId()); m.put("name", t.getName());
        m.put("startDate", t.getStartDate() != null ? t.getStartDate().toString() : null);
        m.put("endDate", t.getEndDate() != null ? t.getEndDate().toString() : null);
        m.put("current", Boolean.TRUE.equals(t.getCurrent()));
        m.put("universityId", t.getUniversity() != null ? t.getUniversity().getId() : null);
        return m;
    }
    private Map<String, Object> sectionMap(Section s) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", s.getId()); m.put("batchCode", s.getBatchCode()); m.put("sectionName", s.getSectionName());
        m.put("currentSemester", s.getCurrentSemester()); m.put("status", s.getStatus());
        m.put("programId", s.getProgram() != null ? s.getProgram().getId() : null);
        m.put("programCode", s.getProgram() != null ? s.getProgram().getCode() : null);
        m.put("label", s.getBatchCode() + "-" + (s.getProgram() != null ? s.getProgram().getCode() : "") + "-" + s.getSectionName());
        return m;
    }
    public static Map<String, Object> offeringMap(CourseOffering o) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", o.getId()); m.put("status", o.getStatus());
        m.put("courseId", o.getCourse() != null ? o.getCourse().getId() : null);
        m.put("courseName", o.getCourse() != null ? o.getCourse().getCourseName() : null);
        m.put("courseCode", o.getCourse() != null ? o.getCourse().getCourseCode() : null);
        m.put("teacherId", o.getTeacher() != null ? o.getTeacher().getTeacherId() : null);
        m.put("teacherName", o.getTeacher() != null && o.getTeacher().getUser() != null ? o.getTeacher().getUser().getFullName() : null);
        m.put("sectionId", o.getSection() != null ? o.getSection().getId() : null);
        if (o.getSection() != null) {
            Section s = o.getSection();
            m.put("sectionLabel", s.getBatchCode() + "-" + (s.getProgram() != null ? s.getProgram().getCode() : "") + "-" + s.getSectionName());
            m.put("programCode", s.getProgram() != null ? s.getProgram().getCode() : null);
            m.put("departmentName", s.getProgram() != null && s.getProgram().getDepartment() != null ? s.getProgram().getDepartment().getName() : null);
        }
        m.put("termId", o.getTerm() != null ? o.getTerm().getId() : null);
        m.put("termName", o.getTerm() != null ? o.getTerm().getName() : null);
        return m;
    }
    private Map<String, Object> enrollmentMap(Enrollment e) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", e.getId()); m.put("rollNo", e.getRollNo()); m.put("status", e.getStatus());
        m.put("enrollmentDate", e.getEnrollmentDate() != null ? e.getEnrollmentDate().toString() : null);
        m.put("offeringId", e.getOffering() != null ? e.getOffering().getId() : null);
        if (e.getOffering() != null) m.putAll(offeringMap(e.getOffering()));
        m.put("id", e.getId());
        students.findById(e.getRollNo()).ifPresent(s -> {
            m.put("studentName", s.getUser() != null ? s.getUser().getFullName() : null);
            m.put("studentEmail", s.getUser() != null ? s.getUser().getEmail() : null);
        });
        return m;
    }
    @GetMapping("/departments")
    public ResponseEntity<?> getDepartments(HttpServletRequest r) {
        User user = access.current(r);
        return ResponseEntity.ok(departments.findByUniversity_Id(access.universityId(user)).stream().map(this::deptMap).toList());
    }
    @PostMapping("/departments")
    public ResponseEntity<?> addDepartment(HttpServletRequest r, @RequestBody Map<String, Object> b) {
        User user = admin(r);
        Department d = new Department();
        d.setCode(str(b, "code") != null ? str(b, "code").toUpperCase() : null); d.setName(str(b, "name")); d.setStatus("ACTIVE");
        d.setUniversity(user.getUniversity());
        if (d.getCode() == null || d.getName() == null) return bad("Code and name are required");
        if (departments.existsByUniversity_IdAndCodeIgnoreCase(access.universityId(user), d.getCode())) return bad("Department code already exists in your university");
        return ResponseEntity.status(201).body(deptMap(departments.save(d)));
    }
    @PutMapping("/departments/{id}")
    public ResponseEntity<?> updateDepartment(HttpServletRequest r, @PathVariable Long id, @RequestBody Map<String, Object> b) {
        User user = admin(r);
        Department d = departments.findById(id).orElse(null);
        if (d == null || !access.sameUniversity(user, access.departmentUniversityId(d))) return ResponseEntity.status(404).body(Map.of("message", "Department not found"));
        if (str(b, "code") != null && !str(b, "code").equalsIgnoreCase(d.getCode())
                && departments.existsByUniversity_IdAndCodeIgnoreCase(access.universityId(user), str(b, "code"))) return bad("Department code already exists in your university");
        if (str(b, "status") != null && !validStatus(str(b, "status").toUpperCase())) return bad("Status must be ACTIVE or INACTIVE");
        if (str(b, "code") != null) d.setCode(str(b, "code").toUpperCase());
        if (str(b, "name") != null) d.setName(str(b, "name"));
        if (str(b, "status") != null) d.setStatus(str(b, "status").toUpperCase());
        return ResponseEntity.ok(deptMap(departments.save(d)));
    }
    @DeleteMapping("/departments/{id}")
    public ResponseEntity<?> deleteDepartment(HttpServletRequest r, @PathVariable Long id) {
        User user = admin(r);
        Department d = departments.findById(id).orElse(null);
        if (d == null || !access.sameUniversity(user, access.departmentUniversityId(d))) return ResponseEntity.status(404).body(Map.of("message", "Department not found"));
        try { departments.deleteById(id); return ResponseEntity.ok(Map.of("message", "Deleted")); }
        catch (Exception ex) { return bad("Department is in use"); }
    }
    @GetMapping("/programs")
    public ResponseEntity<?> getPrograms(HttpServletRequest r) {
        User user = access.current(r);
        return ResponseEntity.ok(programs.findByDepartment_University_Id(access.universityId(user)).stream().map(this::programMap).toList());
    }
    @PostMapping("/programs")
    public ResponseEntity<?> addProgram(HttpServletRequest r, @RequestBody Map<String, Object> b) {
        User user = admin(r);
        Program p = new Program();
        if (!applyProgram(user, p, b)) return bad("Department does not belong to your university");
        if (p.getDepartment() == null || p.getCode() == null || p.getName() == null) return bad("Department, code and name are required");
        if (!validStatus(p.getStatus())) return bad("Status must be ACTIVE or INACTIVE");
        if (p.getDurationSemesters() != null && p.getDurationSemesters() < 1) return bad("Duration must be at least 1 semester");
        if (programs.existsByDepartment_IdAndCodeIgnoreCase(p.getDepartment().getId(), p.getCode())) return bad("Program code already exists in this department");
        return ResponseEntity.status(201).body(programMap(programs.save(p)));
    }
    private boolean applyProgram(User user, Program p, Map<String, Object> b) {
        if (lng(b, "departmentId") != null) {
            Department d = departments.findById(lng(b, "departmentId")).orElse(null);
            if (d == null || !access.sameUniversity(user, access.departmentUniversityId(d))) return false;
            p.setDepartment(d);
        }
        if (str(b, "code") != null) p.setCode(str(b, "code").toUpperCase());
        if (str(b, "name") != null) p.setName(str(b, "name"));
        if (integer(b, "durationSemesters") != null) p.setDurationSemesters(integer(b, "durationSemesters"));
        p.setStatus(str(b, "status") != null ? str(b, "status").toUpperCase() : (p.getStatus() == null ? "ACTIVE" : p.getStatus()));
        return true;
    }
    @PutMapping("/programs/{id}")
    public ResponseEntity<?> updateProgram(HttpServletRequest r, @PathVariable Long id, @RequestBody Map<String, Object> b) {
        User user = admin(r);
        Program p = programs.findById(id).orElse(null);
        if (p == null || !access.sameUniversity(user, access.programUniversityId(p))) return ResponseEntity.status(404).body(Map.of("message", "Program not found"));
        if (!applyProgram(user, p, b)) return bad("Department does not belong to your university");
        if (p.getCode() == null || p.getName() == null) return bad("Code and name are required");
        if (!validStatus(p.getStatus())) return bad("Status must be ACTIVE or INACTIVE");
        if (p.getDurationSemesters() != null && p.getDurationSemesters() < 1) return bad("Duration must be at least 1 semester");
        if (p.getDepartment() != null && programs.existsByDepartment_IdAndCodeIgnoreCaseAndIdNot(p.getDepartment().getId(), p.getCode(), id)) return bad("Program code already exists in this department");
        return ResponseEntity.ok(programMap(programs.save(p)));
    }
    @DeleteMapping("/programs/{id}")
    public ResponseEntity<?> deleteProgram(HttpServletRequest r, @PathVariable Long id) {
        User user = admin(r);
        Program p = programs.findById(id).orElse(null);
        if (p == null || !access.sameUniversity(user, access.programUniversityId(p))) return ResponseEntity.status(404).body(Map.of("message", "Program not found"));
        try { programs.deleteById(id); return ResponseEntity.ok(Map.of("message", "Deleted")); }
        catch (Exception ex) { return bad("Program is in use"); }
    }
    @GetMapping("/terms")
    public ResponseEntity<?> getTerms(HttpServletRequest r) {
        User user = access.current(r);
        return ResponseEntity.ok(terms.findByUniversity_Id(access.universityId(user)).stream().map(this::termMap).toList());
    }
    @PostMapping("/terms")
    public ResponseEntity<?> addTerm(HttpServletRequest r, @RequestBody Map<String, Object> b) {
        User user = admin(r);
        AcademicTerm t = new AcademicTerm();
        applyTerm(t, b);
        t.setUniversity(user.getUniversity());
        if (t.getName() == null) return bad("Term name is required");
        if (t.getStartDate() != null && t.getEndDate() != null && !t.getEndDate().isAfter(t.getStartDate())) return bad("Term end date must be after start date");
        if (terms.existsByUniversity_IdAndNameIgnoreCase(access.universityId(user), t.getName())) return bad("Term already exists in your university");
        if (Boolean.TRUE.equals(t.getCurrent())) clearCurrentTerm(user, null);
        return ResponseEntity.status(201).body(termMap(terms.save(t)));
    }
    private void clearCurrentTerm(User user, Long exceptId) {
        for (AcademicTerm t : terms.findByUniversity_Id(access.universityId(user))) {
            if (exceptId == null || !t.getId().equals(exceptId)) { t.setCurrent(false); terms.save(t); }
        }
    }
    private void applyTerm(AcademicTerm t, Map<String, Object> b) {
        if (str(b, "name") != null) t.setName(str(b, "name"));
        if (str(b, "startDate") != null) t.setStartDate(LocalDate.parse(str(b, "startDate")));
        if (str(b, "endDate") != null) t.setEndDate(LocalDate.parse(str(b, "endDate")));
        if (b.get("current") != null) t.setCurrent(Boolean.valueOf(b.get("current").toString()));
    }
    @PutMapping("/terms/{id}")
    public ResponseEntity<?> updateTerm(HttpServletRequest r, @PathVariable Long id, @RequestBody Map<String, Object> b) {
        User user = admin(r);
        AcademicTerm t = terms.findById(id).orElse(null);
        if (t == null || !access.sameUniversity(user, access.termUniversityId(t))) return ResponseEntity.status(404).body(Map.of("message", "Term not found"));
        if (str(b, "name") != null && !str(b, "name").equalsIgnoreCase(t.getName())
                && terms.existsByUniversity_IdAndNameIgnoreCase(access.universityId(user), str(b, "name"))) return bad("Term already exists in your university");
        applyTerm(t, b);
        if (t.getStartDate() != null && t.getEndDate() != null && !t.getEndDate().isAfter(t.getStartDate())) return bad("Term end date must be after start date");
        if (Boolean.TRUE.equals(t.getCurrent())) clearCurrentTerm(user, id);
        return ResponseEntity.ok(termMap(terms.save(t)));
    }
    @DeleteMapping("/terms/{id}")
    public ResponseEntity<?> deleteTerm(HttpServletRequest r, @PathVariable Long id) {
        User user = admin(r);
        AcademicTerm t = terms.findById(id).orElse(null);
        if (t == null || !access.sameUniversity(user, access.termUniversityId(t))) return ResponseEntity.status(404).body(Map.of("message", "Term not found"));
        try { terms.deleteById(id); return ResponseEntity.ok(Map.of("message", "Deleted")); }
        catch (Exception ex) { return bad("Term is in use"); }
    }
    @GetMapping("/sections")
    public ResponseEntity<?> getSections(HttpServletRequest r) {
        User user = access.current(r);
        return ResponseEntity.ok(sections.findByProgram_Department_University_Id(access.universityId(user)).stream().map(this::sectionMap).toList());
    }
    @PostMapping("/sections")
    public ResponseEntity<?> addSection(HttpServletRequest r, @RequestBody Map<String, Object> b) {
        User user = admin(r);
        Section s = new Section();
        if (!applySection(user, s, b)) return bad("Program does not belong to your university");
        if (s.getProgram() == null || s.getBatchCode() == null || s.getSectionName() == null) return bad("Program, batch and section name are required");
        if (!validStatus(s.getStatus())) return bad("Status must be ACTIVE or INACTIVE");
        if (s.getCurrentSemester() != null && s.getCurrentSemester() < 1) return bad("Current semester must be at least 1");
        if (sections.existsByProgram_IdAndBatchCodeIgnoreCaseAndSectionNameIgnoreCase(s.getProgram().getId(), s.getBatchCode(), s.getSectionName())) return bad("This section already exists in this program");
        return ResponseEntity.status(201).body(sectionMap(sections.save(s)));
    }
    private boolean applySection(User user, Section s, Map<String, Object> b) {
        if (lng(b, "programId") != null) {
            Program program = programs.findById(lng(b, "programId")).orElse(null);
            if (program == null || !access.sameUniversity(user, access.programUniversityId(program))) return false;
            s.setProgram(program);
        }
        if (str(b, "batchCode") != null) s.setBatchCode(str(b, "batchCode").toUpperCase());
        if (str(b, "sectionName") != null) s.setSectionName(str(b, "sectionName").toUpperCase());
        if (integer(b, "currentSemester") != null) s.setCurrentSemester(integer(b, "currentSemester"));
        s.setStatus(str(b, "status") != null ? str(b, "status").toUpperCase() : (s.getStatus() == null ? "ACTIVE" : s.getStatus()));
        return true;
    }
    @PutMapping("/sections/{id}")
    public ResponseEntity<?> updateSection(HttpServletRequest r, @PathVariable Long id, @RequestBody Map<String, Object> b) {
        User user = admin(r);
        Section s = sections.findById(id).orElse(null);
        if (s == null || !access.sameUniversity(user, access.sectionUniversityId(s))) return ResponseEntity.status(404).body(Map.of("message", "Section not found"));
        if (!applySection(user, s, b)) return bad("Program does not belong to your university");
        if (s.getBatchCode() == null || s.getSectionName() == null) return bad("Batch and section name are required");
        if (!validStatus(s.getStatus())) return bad("Status must be ACTIVE or INACTIVE");
        if (s.getCurrentSemester() != null && s.getCurrentSemester() < 1) return bad("Current semester must be at least 1");
        if (s.getProgram() != null && sections.existsByProgram_IdAndBatchCodeIgnoreCaseAndSectionNameIgnoreCaseAndIdNot(s.getProgram().getId(), s.getBatchCode(), s.getSectionName(), id)) return bad("This section already exists in this program");
        return ResponseEntity.ok(sectionMap(sections.save(s)));
    }
    @DeleteMapping("/sections/{id}")
    public ResponseEntity<?> deleteSection(HttpServletRequest r, @PathVariable Long id) {
        User user = admin(r);
        Section s = sections.findById(id).orElse(null);
        if (s == null || !access.sameUniversity(user, access.sectionUniversityId(s))) return ResponseEntity.status(404).body(Map.of("message", "Section not found"));
        try { sections.deleteById(id); return ResponseEntity.ok(Map.of("message", "Deleted")); }
        catch (Exception ex) { return bad("Section is in use"); }
    }
    @GetMapping("/offerings")
    public ResponseEntity<?> getOfferings(HttpServletRequest r) {
        User user = access.current(r);
        List<CourseOffering> list;
        if (user.getRole() == User.Role.ADMIN) list = offerings.findBySection_Program_Department_University_Id(access.universityId(user));
        else if (user.getRole() == User.Role.TEACHER) list = offerings.findAllById(access.teacherOfferingIds(user));
        else list = offerings.findAllById(access.enrolledOfferingIds(user));
        return ResponseEntity.ok(list.stream().map(UniversityController::offeringMap).toList());
    }
    @GetMapping("/my-offerings")
    public ResponseEntity<?> myOfferings(HttpServletRequest r) { return getOfferings(r); }
    private boolean applyOffering(User user, CourseOffering o, Map<String, Object> b) {
        if (lng(b, "courseId") != null) {
            Course course = courses.findById(lng(b, "courseId")).orElse(null);
            if (course == null || !access.sameUniversity(user, access.courseUniversityId(course))) return false;
            o.setCourse(course);
        }
        if (lng(b, "teacherId") != null) {
            Teacher teacher = teachers.findById(lng(b, "teacherId")).orElse(null);
            if (teacher == null || teacher.getUser() == null
                    || !access.sameUniversity(user, teacher.getUser().getUniversity() != null ? teacher.getUser().getUniversity().getId() : null)) return false;
            o.setTeacher(teacher);
        }
        if (lng(b, "sectionId") != null) {
            Section section = sections.findById(lng(b, "sectionId")).orElse(null);
            if (section == null || !access.sameUniversity(user, access.sectionUniversityId(section))) return false;
            o.setSection(section);
        }
        if (lng(b, "termId") != null) {
            AcademicTerm term = terms.findById(lng(b, "termId")).orElse(null);
            if (term == null || !access.sameUniversity(user, access.termUniversityId(term))) return false;
            o.setTerm(term);
        }
        o.setStatus(str(b, "status") != null ? str(b, "status").toUpperCase() : (o.getStatus() == null ? "ACTIVE" : o.getStatus()));
        return o.getCourse() != null && o.getTeacher() != null && o.getSection() != null && o.getTerm() != null;
    }
    @PostMapping("/offerings")
    public ResponseEntity<?> addOffering(HttpServletRequest r, @RequestBody Map<String, Object> b) {
        User user = admin(r);
        CourseOffering o = new CourseOffering();
        if (!applyOffering(user, o, b)) return bad("Course, teacher, section and term of your university are required");
        if (!validStatus(o.getStatus())) return bad("Status must be ACTIVE or INACTIVE");
        CourseOffering saved;
        try { saved = offerings.save(o); }
        catch (Exception ex) { return bad("Offering already exists for this course, section and term"); }
        if (saved.getSection() != null && saved.getCourse() != null) {
            for (Student student : students.findBySection_Id(saved.getSection().getId())) {
                if (student.getUser() == null || student.getUser().getStatus() != User.Status.ACTIVE) continue;
                if (!enrollments.existsByRollNoAndOffering_IdAndStatus(student.getRollNo(), saved.getId(), "ENROLLED")) {
                    Enrollment enrollment = new Enrollment();
                    enrollment.setRollNo(student.getRollNo());
                    enrollment.setCourse(saved.getCourse());
                    enrollment.setOffering(saved);
                    enrollment.setEnrollmentDate(LocalDate.now());
                    enrollment.setStatus("ENROLLED");
                    enrollments.save(enrollment);
                }
            }
        }
        return ResponseEntity.status(201).body(offeringMap(saved));
    }
    @PutMapping("/offerings/{id}")
    public ResponseEntity<?> updateOffering(HttpServletRequest r, @PathVariable Long id, @RequestBody Map<String, Object> b) {
        User user = admin(r);
        CourseOffering o = offerings.findById(id).orElse(null);
        if (o == null || !access.sameUniversity(user, access.offeringUniversityId(o))) return ResponseEntity.status(404).body(Map.of("message", "Offering not found"));
        Long oldCourseId = o.getCourse() != null ? o.getCourse().getId() : null;
        Long oldTeacherId = o.getTeacher() != null ? o.getTeacher().getTeacherId() : null;
        Long oldSectionId = o.getSection() != null ? o.getSection().getId() : null;
        Long oldTermId = o.getTerm() != null ? o.getTerm().getId() : null;
        boolean identityChange = (lng(b, "courseId") != null && !lng(b, "courseId").equals(oldCourseId))
            || (lng(b, "teacherId") != null && !lng(b, "teacherId").equals(oldTeacherId))
            || (lng(b, "sectionId") != null && !lng(b, "sectionId").equals(oldSectionId))
            || (lng(b, "termId") != null && !lng(b, "termId").equals(oldTermId));
        if (identityChange) {
            List<Long> offeringExamIds = exams.findByOffering_Id(id).stream().map(Exam::getId).toList();
            boolean hasDependents = enrollments.existsByOffering_Id(id)
                || exams.existsByOffering_Id(id)
                || materials.existsByOfferingId(id)
                || (!offeringExamIds.isEmpty() && attempts.existsByExamIdIn(offeringExamIds));
            if (hasDependents) return bad("Course, teacher, section and term cannot be changed because students, exams or material already depend on this offering. Create a new offering instead.");
        }
        if (!applyOffering(user, o, b)) return bad("Course, teacher, section and term of your university are required");
        if (!validStatus(o.getStatus())) return bad("Status must be ACTIVE or INACTIVE");
        CourseOffering saved = offerings.save(o);
        if (identityChange && saved.getSection() != null && saved.getCourse() != null) {
            for (Student student : students.findBySection_Id(saved.getSection().getId())) {
                if (student.getUser() == null || student.getUser().getStatus() != User.Status.ACTIVE) continue;
                if (!enrollments.existsByRollNoAndOffering_IdAndStatus(student.getRollNo(), saved.getId(), "ENROLLED")) {
                    Enrollment enrollment = new Enrollment();
                    enrollment.setRollNo(student.getRollNo());
                    enrollment.setCourse(saved.getCourse());
                    enrollment.setOffering(saved);
                    enrollment.setEnrollmentDate(LocalDate.now());
                    enrollment.setStatus("ENROLLED");
                    enrollments.save(enrollment);
                }
            }
        }
        return ResponseEntity.ok(offeringMap(saved));
    }
    @DeleteMapping("/offerings/{id}")
    public ResponseEntity<?> deleteOffering(HttpServletRequest r, @PathVariable Long id) {
        User user = admin(r);
        CourseOffering o = offerings.findById(id).orElse(null);
        if (o == null || !access.sameUniversity(user, access.offeringUniversityId(o))) return ResponseEntity.status(404).body(Map.of("message", "Offering not found"));
        try { offerings.deleteById(id); return ResponseEntity.ok(Map.of("message", "Deleted")); }
        catch (Exception ex) { return bad("Offering is in use"); }
    }
    @GetMapping("/enrollments")
    public ResponseEntity<?> getEnrollments(HttpServletRequest r) {
        User user = access.current(r);
        List<Enrollment> list;
        if (user.getRole() == User.Role.ADMIN) list = enrollments.findByOffering_Section_Program_Department_University_Id(access.universityId(user));
        else if (user.getRole() == User.Role.TEACHER) {
            List<Long> ids = access.teacherOfferingIds(user);
            list = enrollments.findByOffering_Section_Program_Department_University_Id(access.universityId(user)).stream()
                .filter(e -> e.getOffering() != null && ids.contains(e.getOffering().getId())).toList();
        } else {
            list = enrollments.findByRollNoAndStatus(access.student(user).getRollNo(), "ENROLLED");
        }
        return ResponseEntity.ok(list.stream().map(this::enrollmentMap).toList());
    }
    @PostMapping("/enrollments")
    public ResponseEntity<?> addEnrollment(HttpServletRequest r, @RequestBody Map<String, Object> b) {
        User user = admin(r);
        Integer rollNo = integer(b, "rollNo");
        Long offeringId = lng(b, "offeringId");
        if (rollNo == null || offeringId == null) return bad("Roll number and offering are required");
        Student student = students.findById(rollNo).orElse(null);
        if (student == null || student.getUser() == null
                || !access.sameUniversity(user, student.getUser().getUniversity() != null ? student.getUser().getUniversity().getId() : null)) {
            return bad("Student roll number not found in your university");
        }
        CourseOffering offering = offerings.findById(offeringId).orElse(null);
        if (offering == null || !access.sameUniversity(user, access.offeringUniversityId(offering))) return bad("Offering not found");
        if (student.getSection() == null || offering.getSection() == null
                || !student.getSection().getId().equals(offering.getSection().getId())) {
            return bad("Student can only be enrolled in an offering of their own section");
        }
        Enrollment e = new Enrollment();
        e.setRollNo(rollNo);
        e.setOffering(offering);
        e.setCourse(offering.getCourse());
        e.setEnrollmentDate(LocalDate.now());
        e.setStatus(str(b, "status") != null ? str(b, "status").toUpperCase() : "ENROLLED");
        if (!"ENROLLED".equals(e.getStatus()) && !"DROPPED".equals(e.getStatus()) && !"COMPLETED".equals(e.getStatus())) return bad("Status must be ENROLLED, DROPPED or COMPLETED");
        try { return ResponseEntity.status(201).body(enrollmentMap(enrollments.save(e))); }
        catch (Exception ex) { return bad("Student is already enrolled in this offering"); }
    }
    @PutMapping("/enrollments/{id}")
    public ResponseEntity<?> updateEnrollment(HttpServletRequest r, @PathVariable Long id, @RequestBody Map<String, Object> b) {
        User user = admin(r);
        Enrollment e = enrollments.findById(id).orElse(null);
        if (e == null || !access.sameUniversity(user, access.offeringUniversityId(e.getOffering()))) return ResponseEntity.status(404).body(Map.of("message", "Enrollment not found"));
        if (str(b, "status") != null) {
            String status = str(b, "status").toUpperCase();
            if (!"ENROLLED".equals(status) && !"DROPPED".equals(status) && !"COMPLETED".equals(status)) return bad("Status must be ENROLLED, DROPPED or COMPLETED");
            e.setStatus(status);
        }
        return ResponseEntity.ok(enrollmentMap(enrollments.save(e)));
    }
    @DeleteMapping("/enrollments/{id}")
    public ResponseEntity<?> deleteEnrollment(HttpServletRequest r, @PathVariable Long id) {
        User user = admin(r);
        Enrollment e = enrollments.findById(id).orElse(null);
        if (e == null || !access.sameUniversity(user, access.offeringUniversityId(e.getOffering()))) return ResponseEntity.status(404).body(Map.of("message", "Enrollment not found"));
        enrollments.deleteById(id);
        return ResponseEntity.ok(Map.of("message", "Deleted"));
    }
    @GetMapping("/hierarchy")
    public ResponseEntity<?> hierarchy(HttpServletRequest r) {
        User user = access.current(r);
        Long universityId = access.universityId(user);
        List<Program> scopedPrograms = programs.findByDepartment_University_Id(universityId);
        List<Section> scopedSections = sections.findByProgram_Department_University_Id(universityId);
        List<CourseOffering> scopedOfferings = offerings.findBySection_Program_Department_University_Id(universityId);
        List<Map<String, Object>> tree = new ArrayList<>();
        for (Department d : departments.findByUniversity_Id(universityId)) {
            Map<String, Object> dept = deptMap(d);
            List<Map<String, Object>> programNodes = new ArrayList<>();
            for (Program p : scopedPrograms) {
                if (p.getDepartment() == null || !p.getDepartment().getId().equals(d.getId())) continue;
                Map<String, Object> program = programMap(p);
                List<Map<String, Object>> sectionNodes = new ArrayList<>();
                for (Section s : scopedSections) {
                    if (s.getProgram() == null || !s.getProgram().getId().equals(p.getId())) continue;
                    Map<String, Object> section = sectionMap(s);
                    section.put("offerings", scopedOfferings.stream()
                        .filter(o -> o.getSection() != null && o.getSection().getId().equals(s.getId()))
                        .map(UniversityController::offeringMap).toList());
                    sectionNodes.add(section);
                }
                program.put("sections", sectionNodes);
                programNodes.add(program);
            }
            dept.put("programs", programNodes);
            tree.add(dept);
        }
        return ResponseEntity.ok(tree);
    }
}
