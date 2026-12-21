package com.smartexam.backend.service;
import com.smartexam.backend.entity.*;
import com.smartexam.backend.repository.*;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import java.util.List;
@Service
public class AccessService {
    private final TeacherRepository teacherRepository;
    private final StudentRepository studentRepository;
    private final EnrollmentRepository enrollmentRepository;
    private final CourseOfferingRepository offeringRepository;
    public AccessService(TeacherRepository teacherRepository, StudentRepository studentRepository,
                         EnrollmentRepository enrollmentRepository, CourseOfferingRepository offeringRepository) {
        this.teacherRepository = teacherRepository;
        this.studentRepository = studentRepository;
        this.enrollmentRepository = enrollmentRepository;
        this.offeringRepository = offeringRepository;
    }
    public User current(HttpServletRequest request) {
        Object value = request.getAttribute("currentUser");
        if (value instanceof User user) return user;
        throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Unauthorized");
    }
    public void requireRole(User user, User.Role... roles) {
        for (User.Role role : roles) if (user.getRole() == role) return;
        throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Forbidden");
    }
    public Long universityId(User user) {
        if (user == null || user.getUniversity() == null || user.getUniversity().getId() == null) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "University is not assigned to this account. Run the multi-university migration first.");
        }
        return user.getUniversity().getId();
    }
    public boolean sameUniversity(User user, Long otherUniversityId) {
        return user != null && user.getUniversity() != null && user.getUniversity().getId() != null
            && otherUniversityId != null && user.getUniversity().getId().equals(otherUniversityId);
    }
    public boolean sameUniversityId(University university, Long otherUniversityId) {
        return university != null && university.getId() != null && otherUniversityId != null
            && university.getId().equals(otherUniversityId);
    }
    public void requireSameUniversity(User user, Long otherUniversityId) {
        if (!sameUniversity(user, otherUniversityId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Forbidden");
        }
    }
    public Long departmentUniversityId(Department department) {
        return department != null && department.getUniversity() != null ? department.getUniversity().getId() : null;
    }
    public Long programUniversityId(Program program) {
        return program != null ? departmentUniversityId(program.getDepartment()) : null;
    }
    public Long sectionUniversityId(Section section) {
        return section != null ? programUniversityId(section.getProgram()) : null;
    }
    public Long courseUniversityId(Course course) {
        return course != null ? departmentUniversityId(course.getDepartment()) : null;
    }
    public Long termUniversityId(AcademicTerm term) {
        return term != null && term.getUniversity() != null ? term.getUniversity().getId() : null;
    }
    public Long offeringUniversityId(CourseOffering offering) {
        if (offering == null) return null;
        Long id = sectionUniversityId(offering.getSection());
        if (id != null) return id;
        id = termUniversityId(offering.getTerm());
        if (id != null) return id;
        id = courseUniversityId(offering.getCourse());
        if (id != null) return id;
        return offering.getTeacher() != null && offering.getTeacher().getUser() != null
            && offering.getTeacher().getUser().getUniversity() != null
            ? offering.getTeacher().getUser().getUniversity().getId() : null;
    }
    public Long examUniversityId(Exam exam) {
        if (exam == null) return null;
        Long id = offeringUniversityId(exam.getOffering());
        if (id != null) return id;
        id = courseUniversityId(exam.getCourse());
        if (id != null) return id;
        return exam.getTeacher() != null && exam.getTeacher().getUser() != null
            && exam.getTeacher().getUser().getUniversity() != null
            ? exam.getTeacher().getUser().getUniversity().getId() : null;
    }
    public void requireDepartment(User user, Department department) { requireSameUniversity(user, departmentUniversityId(department)); }
    public void requireProgram(User user, Program program) { requireSameUniversity(user, programUniversityId(program)); }
    public void requireSection(User user, Section section) { requireSameUniversity(user, sectionUniversityId(section)); }
    public void requireCourse(User user, Course course) { requireSameUniversity(user, courseUniversityId(course)); }
    public void requireTerm(User user, AcademicTerm term) { requireSameUniversity(user, termUniversityId(term)); }
    public void requireOffering(User user, CourseOffering offering) { requireSameUniversity(user, offeringUniversityId(offering)); }
    public void requireExamUniversity(User user, Exam exam) { requireSameUniversity(user, examUniversityId(exam)); }
    public Teacher teacher(User user) {
        return teacherRepository.findByUser_Id(user.getId())
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN, "Teacher profile not found"));
    }
    public Student student(User user) {
        return studentRepository.findByUser_Id(user.getId())
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN, "Student profile not found"));
    }
    public List<Long> enrolledOfferingIds(User user) {
        Student student = student(user);
        if (student.getSection() == null || student.getSection().getId() == null) return List.of();
        Long sectionId = student.getSection().getId();
        return enrollmentRepository.findByRollNoAndStatus(student.getRollNo(), "ENROLLED").stream()
            .filter(e -> e.getOffering() != null)
            .filter(e -> sameUniversity(user, offeringUniversityId(e.getOffering())))
            .filter(e -> "ACTIVE".equals(e.getOffering().getStatus()))
            .filter(e -> e.getOffering().getSection() != null
                && sectionId.equals(e.getOffering().getSection().getId()))
            .map(e -> e.getOffering().getId()).toList();
    }
    public List<Long> teacherOfferingIds(User user) {
        return offeringRepository.findByTeacher_TeacherId(teacher(user).getTeacherId()).stream()
            .filter(o -> sameUniversity(user, offeringUniversityId(o)))
            .map(CourseOffering::getId).toList();
    }
    public boolean isEnrolled(User user, Long offeringId) {
        if (offeringId == null) return false;
        CourseOffering offering = offeringRepository.findById(offeringId).orElse(null);
        if (offering == null || !"ACTIVE".equals(offering.getStatus()) || !sameUniversity(user, offeringUniversityId(offering))) return false;
        Student student = student(user);
        if (student.getSection() == null || student.getSection().getId() == null
                || offering.getSection() == null
                || !student.getSection().getId().equals(offering.getSection().getId())) return false;
        return enrollmentRepository.existsByRollNoAndOffering_IdAndStatus(student.getRollNo(), offeringId, "ENROLLED");
    }
    public boolean ownsExam(User user, Exam exam) {
        return user.getRole() == User.Role.TEACHER && exam.getTeacher() != null
            && sameUniversity(user, examUniversityId(exam))
            && exam.getTeacher().getTeacherId().equals(teacher(user).getTeacherId());
    }
    public void requireExamOwner(User user, Exam exam) {
        if (!ownsExam(user, exam)) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Forbidden");
    }
    public void requireExamView(User user, Exam exam) {
        requireExamUniversity(user, exam);
        if (user.getRole() == User.Role.ADMIN || ownsExam(user, exam)) return;
        if (user.getRole() == User.Role.STUDENT && exam.getOffering() != null && isEnrolled(user, exam.getOffering().getId())) return;
        throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Forbidden");
    }
    public void requireOfferingOwner(User user, CourseOffering offering) {
        if (user.getRole() != User.Role.TEACHER || offering.getTeacher() == null
                || !sameUniversity(user, offeringUniversityId(offering))
                || !offering.getTeacher().getTeacherId().equals(teacher(user).getTeacherId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Forbidden");
        }
    }
}
