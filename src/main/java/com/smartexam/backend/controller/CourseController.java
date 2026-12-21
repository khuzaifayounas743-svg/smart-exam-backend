package com.smartexam.backend.controller;
import com.smartexam.backend.entity.*;
import com.smartexam.backend.repository.*;
import com.smartexam.backend.service.AccessService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.transaction.annotation.Transactional;
import java.util.*;
@RestController
@Transactional
@RequestMapping("/api/courses")
@CrossOrigin(origins = "*")
public class CourseController {
    private final CourseRepository courseRepository;
    private final DepartmentRepository departmentRepository;
    private final CourseOfferingRepository offeringRepository;
    private final AccessService access;
    public CourseController(CourseRepository courseRepository, DepartmentRepository departmentRepository,
                            CourseOfferingRepository offeringRepository, AccessService access) {
        this.courseRepository = courseRepository;
        this.departmentRepository = departmentRepository;
        this.offeringRepository = offeringRepository;
        this.access = access;
    }
    public static Map<String, Object> courseMap(Course c) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", c.getId());
        m.put("courseName", c.getCourseName());
        m.put("courseCode", c.getCourseCode());
        m.put("description", c.getDescription());
        m.put("creditHours", c.getCreditHours());
        m.put("status", c.getStatus());
        m.put("departmentId", c.getDepartment() != null ? c.getDepartment().getId() : null);
        m.put("departmentName", c.getDepartment() != null ? c.getDepartment().getName() : null);
        return m;
    }
    private boolean apply(User user, Course course, Map<String, Object> body) {
        if (body.get("courseName") != null) course.setCourseName(body.get("courseName").toString().trim());
        if (body.containsKey("courseCode")) course.setCourseCode(body.get("courseCode") == null ? null : body.get("courseCode").toString().trim().toUpperCase());
        if (body.containsKey("description")) course.setDescription(body.get("description") == null ? null : body.get("description").toString());
        if (body.get("creditHours") != null) course.setCreditHours(Integer.valueOf(body.get("creditHours").toString()));
        if (body.get("status") != null) course.setStatus(body.get("status").toString().toUpperCase());
        if (body.get("departmentId") != null) {
            Department department = departmentRepository.findById(Long.valueOf(body.get("departmentId").toString())).orElse(null);
            if (department == null || !access.sameUniversity(user, access.departmentUniversityId(department))) return false;
            course.setDepartment(department);
        }
        return true;
    }
    private String validationError(User user, Course course, Long excludeId) {
        if (course.getCourseName() == null || course.getCourseName().isBlank()) return "Course name is required";
        if (course.getCourseCode() == null || course.getCourseCode().isBlank()) return "Course code is required";
        if (course.getDepartment() == null) return "Department is required";
        if (course.getCreditHours() != null && course.getCreditHours() < 0) return "Credit hours cannot be negative";
        if (course.getStatus() != null && !"ACTIVE".equals(course.getStatus()) && !"INACTIVE".equals(course.getStatus())) return "Status must be ACTIVE or INACTIVE";
        Long departmentId = course.getDepartment().getId();
        boolean duplicateCode = excludeId == null
            ? courseRepository.existsByDepartment_IdAndCourseCodeIgnoreCase(departmentId, course.getCourseCode())
            : courseRepository.existsByDepartment_IdAndCourseCodeIgnoreCaseAndIdNot(departmentId, course.getCourseCode(), excludeId);
        if (duplicateCode) return "Course code already exists in this department";
        boolean duplicateName = excludeId == null
            ? courseRepository.existsByDepartment_University_IdAndCourseNameIgnoreCase(access.universityId(user), course.getCourseName())
            : courseRepository.existsByDepartment_IdAndCourseNameIgnoreCaseAndIdNot(departmentId, course.getCourseName(), excludeId);
        if (duplicateName) return "Course already exists";
        return null;
    }
    @GetMapping
    public ResponseEntity<?> getAll(HttpServletRequest request) {
        User user = access.current(request);
        List<Course> courses;
        if (user.getRole() == User.Role.ADMIN) {
            courses = courseRepository.findByDepartment_University_Id(access.universityId(user));
        } else if (user.getRole() == User.Role.TEACHER) {
            courses = offeringRepository.findAllById(access.teacherOfferingIds(user)).stream()
                .map(CourseOffering::getCourse).filter(c -> access.sameUniversity(user, access.courseUniversityId(c))).distinct().toList();
        } else {
            List<Long> ids = access.enrolledOfferingIds(user);
            courses = offeringRepository.findAllById(ids).stream().map(CourseOffering::getCourse)
                .filter(c -> access.sameUniversity(user, access.courseUniversityId(c))).distinct().toList();
        }
        return ResponseEntity.ok(courses.stream().map(CourseController::courseMap).toList());
    }
    @PostMapping
    public ResponseEntity<?> add(HttpServletRequest request, @RequestBody Map<String, Object> body) {
        User user = access.current(request);
        access.requireRole(user, User.Role.ADMIN);
        Course course = new Course();
        if (!apply(user, course, body)) return ResponseEntity.badRequest().body(Map.of("message", "Department does not belong to your university"));
        String error = validationError(user, course, null);
        if (error != null) return ResponseEntity.badRequest().body(Map.of("message", error));
        try {
            return ResponseEntity.status(201).body(courseMap(courseRepository.save(course)));
        } catch (Exception ex) {
            return ResponseEntity.badRequest().body(Map.of("message", "Course code already exists in this department"));
        }
    }
    @PutMapping("/{id}")
    public ResponseEntity<?> update(HttpServletRequest request, @PathVariable Long id, @RequestBody Map<String, Object> body) {
        User user = access.current(request);
        access.requireRole(user, User.Role.ADMIN);
        Course course = courseRepository.findById(id).orElse(null);
        if (course == null || !access.sameUniversity(user, access.courseUniversityId(course))) return ResponseEntity.status(404).body(Map.of("message", "Course not found"));
        if (!apply(user, course, body)) return ResponseEntity.badRequest().body(Map.of("message", "Department does not belong to your university"));
        String error = validationError(user, course, id);
        if (error != null) return ResponseEntity.badRequest().body(Map.of("message", error));
        try {
            return ResponseEntity.ok(courseMap(courseRepository.save(course)));
        } catch (Exception ex) {
            return ResponseEntity.badRequest().body(Map.of("message", "Course code already exists in this department"));
        }
    }
    @DeleteMapping("/{id}")
    public ResponseEntity<?> delete(HttpServletRequest request, @PathVariable Long id) {
        User user = access.current(request);
        access.requireRole(user, User.Role.ADMIN);
        Course course = courseRepository.findById(id).orElse(null);
        if (course == null || !access.sameUniversity(user, access.courseUniversityId(course))) return ResponseEntity.status(404).body(Map.of("message", "Course not found"));
        try {
            courseRepository.deleteById(id);
            return ResponseEntity.ok(Map.of("message", "Deleted"));
        } catch (Exception ex) {
            return ResponseEntity.badRequest().body(Map.of("message", "Course is in use and cannot be deleted"));
        }
    }
}
