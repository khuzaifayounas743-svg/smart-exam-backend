package com.smartexam.backend.controller;
import com.smartexam.backend.entity.*;
import com.smartexam.backend.repository.*;
import com.smartexam.backend.security.JwtService;
import com.smartexam.backend.service.AccessService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import java.util.*;
@RestController
@Transactional
@RequestMapping("/api/users")
@CrossOrigin(origins = "*")
public class UserController {
    private final UserRepository userRepository;
    private final TeacherRepository teacherRepository;
    private final StudentRepository studentRepository;
    private final SystemSettingRepository systemSettingRepository;
    private final DepartmentRepository departmentRepository;
    private final SectionRepository sectionRepository;
    private final CourseOfferingRepository offeringRepository;
    private final EnrollmentRepository enrollmentRepository;
    private final UniversityRepository universityRepository;
    private final ExamAttemptRepository attemptRepository;
    private final ExamRepository examRepository;
    private final ExamMaterialRepository materialRepository;
    private final ResultRepository resultRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final AccessService access;
    public UserController(UserRepository userRepository, TeacherRepository teacherRepository,
                          StudentRepository studentRepository, SystemSettingRepository systemSettingRepository,
                          DepartmentRepository departmentRepository, SectionRepository sectionRepository,
                          CourseOfferingRepository offeringRepository, EnrollmentRepository enrollmentRepository,
                          UniversityRepository universityRepository, ExamAttemptRepository attemptRepository, ExamRepository examRepository,
                          ExamMaterialRepository materialRepository, ResultRepository resultRepository,
                          PasswordEncoder passwordEncoder, JwtService jwtService, AccessService access) {
        this.userRepository = userRepository;
        this.teacherRepository = teacherRepository;
        this.studentRepository = studentRepository;
        this.systemSettingRepository = systemSettingRepository;
        this.departmentRepository = departmentRepository;
        this.sectionRepository = sectionRepository;
        this.offeringRepository = offeringRepository;
        this.enrollmentRepository = enrollmentRepository;
        this.universityRepository = universityRepository;
        this.attemptRepository = attemptRepository;
        this.examRepository = examRepository;
        this.materialRepository = materialRepository;
        this.resultRepository = resultRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.access = access;
    }
    private int nextRollNo() {
        int max = 100;
        Integer studentMax = studentRepository.findMaxRollNo();
        Integer enrollmentMax = enrollmentRepository.findMaxRollNo();
        Integer attemptMax = attemptRepository.findMaxRollNo();
        if (studentMax != null) max = Math.max(max, studentMax);
        if (enrollmentMax != null) max = Math.max(max, enrollmentMax);
        if (attemptMax != null) max = Math.max(max, attemptMax);
        return max + 1;
    }
    private Map<String, Object> userMap(User u) { return userMap(u, true); }
    private Map<String, Object> userMap(User u, boolean includePicture) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", u.getId());
        m.put("fullName", u.getFullName());
        m.put("username", u.getUsername());
        m.put("email", u.getEmail());
        m.put("role", u.getRole() != null ? u.getRole().name() : null);
        m.put("status", u.getStatus() != null ? u.getStatus().name() : null);
        m.put("mustChangePassword", Boolean.TRUE.equals(u.getMustChangePassword()));
        if (includePicture) m.put("profilePictureBase64", u.getProfilePictureBase64());
        m.put("universityId", u.getUniversity() != null ? u.getUniversity().getId() : null);
        m.put("universityName", u.getUniversity() != null ? u.getUniversity().getName() : null);
        m.put("universityCode", u.getUniversity() != null ? u.getUniversity().getCode() : null);
        teacherRepository.findByUser_Id(u.getId()).ifPresent(t -> {
            m.put("teacherId", t.getTeacherId());
            m.put("departmentId", t.getDepartment() != null ? t.getDepartment().getId() : null);
            m.put("departmentName", t.getDepartment() != null ? t.getDepartment().getName() : null);
            m.put("specialization", t.getSpecialization());
            m.put("employeeCode", t.getEmployeeCode());
        });
        studentRepository.findByUser_Id(u.getId()).ifPresent(s -> {
            m.put("rollNo", s.getRollNo());
            m.put("registrationNo", s.getRegistrationNo());
            m.put("sectionId", s.getSection() != null ? s.getSection().getId() : null);
            if (s.getSection() != null) {
                m.put("sectionName", s.getSection().getSectionName());
                m.put("batchCode", s.getSection().getBatchCode());
                m.put("currentSemester", s.getSection().getCurrentSemester());
                m.put("sectionLabel", s.getSection().getBatchCode() + "-"
                    + (s.getSection().getProgram() != null ? s.getSection().getProgram().getCode() : "")
                    + "-" + s.getSection().getSectionName());
            }
            if (s.getSection() != null && s.getSection().getProgram() != null) {
                m.put("programId", s.getSection().getProgram().getId());
                m.put("programCode", s.getSection().getProgram().getCode());
                m.put("programName", s.getSection().getProgram().getName());
                if (s.getSection().getProgram().getDepartment() != null) {
                    m.put("departmentId", s.getSection().getProgram().getDepartment().getId());
                    m.put("departmentCode", s.getSection().getProgram().getDepartment().getCode());
                    m.put("departmentName", s.getSection().getProgram().getDepartment().getName());
                }
            }
        });
        return m;
    }
    @Transactional
    private ResponseEntity<?> createAccount(Map<String, Object> body, boolean mustChange, University university) {
        String email = str(body.get("email"));
        String username = str(body.get("username"));
        String password = str(body.get("password"));
        String fullName = str(body.get("fullName"));
        if (email == null || password == null || fullName == null || username == null) return bad("Full name, username, email and password are required");
        if (!email.matches("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")) return bad("Enter a valid email address");
        if (password.length() < 8) return bad("Temporary password must be at least 8 characters");
        if (userRepository.existsByEmail(email)) return bad("Email already exists");
        if (username != null && userRepository.existsByUsername(username)) return bad("Username already exists");
        User.Role role;
        try { role = User.Role.valueOf(String.valueOf(body.getOrDefault("role", "STUDENT")).toUpperCase()); }
        catch (Exception ex) { return bad("Invalid role"); }
        Section studentSection = null;
        Department teacherDepartment = null;
        Integer studentRollNo = null;
        if (role == User.Role.STUDENT) {
            Long sectionId = lng(body.get("sectionId"));
            if (sectionId == null) return bad("Section is required for a student");
            studentSection = sectionRepository.findById(sectionId).orElse(null);
            if (studentSection == null) return bad("Selected section does not exist");
            if (!access.sameUniversityId(university, access.sectionUniversityId(studentSection))) return bad("Selected section does not belong to your university");
            Long studentDepartmentId = lng(body.get("departmentId"));
            Long studentProgramId = lng(body.get("programId"));
            if (studentDepartmentId == null) return bad("Department is required for a student");
            if (studentProgramId == null) return bad("Program is required for a student");
            if (studentSection.getProgram() == null || !studentSection.getProgram().getId().equals(studentProgramId)
                    || studentSection.getProgram().getDepartment() == null
                    || !studentSection.getProgram().getDepartment().getId().equals(studentDepartmentId)) {
                return bad("Selected section does not belong to the selected department and program");
            }
            String registrationNo = str(body.get("registrationNo"));
            if (registrationNo == null) registrationNo = str(body.get("rollNo"));
            if (registrationNo == null || registrationNo.isBlank()) return bad("Registration number is required for a student");
            registrationNo = registrationNo.trim().toUpperCase();
            if (!registrationNo.matches("[A-Z0-9]+(-[A-Z0-9]+)*")) return bad("Registration number format is invalid. Example: FA25-BSE-001");
            if (university != null && university.getId() != null
                    && studentRepository.existsByRegistrationNoIgnoreCaseAndUser_University_Id(registrationNo, university.getId())) {
                return bad("A student with registration number " + registrationNo + " already exists in your university");
            }
            body.put("registrationNo", registrationNo);
            studentRollNo = nextRollNo();
        }
        if (role == User.Role.TEACHER) {
            Long deptId = lng(body.get("departmentId"));
            if (deptId == null) return bad("Department is required for a teacher");
            teacherDepartment = departmentRepository.findById(deptId).orElse(null);
            if (teacherDepartment == null) return bad("Selected department does not exist");
            if (!access.sameUniversityId(university, access.departmentUniversityId(teacherDepartment))) return bad("Selected department does not belong to your university");
            String employeeCode = str(body.get("employeeCode"));
            if (employeeCode == null || employeeCode.isBlank()) return bad("Employee code is required for a teacher");
            employeeCode = employeeCode.trim().toUpperCase();
            if (!employeeCode.matches("[A-Z0-9]+(-[A-Z0-9]+)*")) return bad("Employee code format is invalid. Example: EMP-001");
            if (university != null && university.getId() != null
                    && teacherRepository.existsByEmployeeCodeIgnoreCaseAndUser_University_Id(employeeCode, university.getId())) {
                return bad("A teacher with employee code " + employeeCode + " already exists in your university");
            }
            body.put("employeeCode", employeeCode);
        }
        User user = new User();
        user.setFullName(fullName);
        user.setUsername(username);
        user.setEmail(email);
        user.setPassword(passwordEncoder.encode(password));
        user.setRole(role);
        user.setStatus(User.Status.ACTIVE);
        user.setMustChangePassword(mustChange);
        user.setUniversity(university);
        user.setTokenVersion(0);
        User saved = userRepository.save(user);
        if (role == User.Role.TEACHER) {
            Teacher teacher = new Teacher();
            teacher.setUser(saved);
            teacher.setSpecialization(str(body.get("specialization")));
            teacher.setEmployeeCode(str(body.get("employeeCode")));
            teacher.setDepartment(teacherDepartment);
            teacherRepository.save(teacher);
        }
        if (role == User.Role.STUDENT) {
            Student student = new Student();
            student.setRollNo(studentRollNo);
            student.setRegistrationNo(str(body.get("registrationNo")));
            student.setUser(saved);
            student.setSection(studentSection);
            studentRepository.save(student);
            for (CourseOffering offering : offeringRepository.findBySection_Program_Department_University_Id(university.getId())) {
                if (offering.getSection() != null && offering.getSection().getId().equals(studentSection.getId())
                        && "ACTIVE".equals(offering.getStatus())
                        && offering.getTerm() != null && Boolean.TRUE.equals(offering.getTerm().getCurrent())) {
                    Enrollment enrollment = new Enrollment();
                    enrollment.setRollNo(studentRollNo);
                    enrollment.setCourse(offering.getCourse());
                    enrollment.setOffering(offering);
                    enrollment.setEnrollmentDate(java.time.LocalDate.now());
                    enrollment.setStatus("ENROLLED");
                    enrollmentRepository.save(enrollment);
                }
            }
        }
        Map<String, Object> out = userMap(saved);
        out.put("message", "Account created successfully");
        return ResponseEntity.status(201).body(out);
    }
    private String str(Object v) {
        if (v == null) return null;
        String s = v.toString().trim();
        return s.isEmpty() ? null : s;
    }
    private Long lng(Object v) {
        if (v == null || v.toString().isBlank()) return null;
        return Long.valueOf(v.toString());
    }
    private ResponseEntity<?> bad(String message) {
        return ResponseEntity.badRequest().body(Map.of("message", message));
    }
    @PostMapping("/register")
    public ResponseEntity<?> registerUser(@RequestBody Map<String, Object> body) {
        String role = String.valueOf(body.getOrDefault("role", "")).toUpperCase();
        if (!"ADMIN".equals(role)) {
            return ResponseEntity.status(403).body(Map.of("message", "Teacher and Student accounts are created by Admin"));
        }
        String providedKey = str(body.get("adminSecretKey"));
        String storedKey = systemSettingRepository.findFirstByUniversityIsNull()
            .map(SystemSetting::getAdminSecretKey)
            .orElseGet(() -> systemSettingRepository.findAll().stream().findFirst()
                .map(SystemSetting::getAdminSecretKey).orElse(null));
        if (providedKey == null || storedKey == null || storedKey.isBlank() || !providedKey.equals(storedKey)) {
            return ResponseEntity.status(403).body(Map.of("message", "Invalid admin secret key."));
        }
        String universityName = str(body.get("universityName"));
        String universityCode = str(body.get("universityCode"));
        if (universityName == null || universityCode == null) {
            return bad("University name and university code are required");
        }
        universityCode = universityCode.toUpperCase();
        if (!universityCode.matches("[A-Z0-9-]{2,30}")) {
            return bad("University code can contain letters, numbers and hyphens only");
        }
        if (universityRepository.existsByCodeIgnoreCase(universityCode)) {
            return bad("University code already exists. Use a different code, or ask your university Admin to create your account.");
        }
        String email = str(body.get("email"));
        String username = str(body.get("username"));
        String password = str(body.get("password"));
        String fullName = str(body.get("fullName"));
        if (email == null || password == null || fullName == null || username == null) return bad("Full name, username, email and password are required");
        if (!email.matches("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")) return bad("Enter a valid email address");
        if (password.length() < 8) return bad("Temporary password must be at least 8 characters");
        if (userRepository.existsByEmail(email)) return bad("Email already exists");
        if (userRepository.existsByUsername(username)) return bad("Username already exists");
        University university = new University();
        university.setName(universityName);
        university.setCode(universityCode);
        university.setStatus("ACTIVE");
        university.setCreatedAt(java.time.LocalDateTime.now());
        University savedUniversity = universityRepository.save(university);
        return createAccount(body, false, savedUniversity);
    }
    @PostMapping("/admin-create")
    public ResponseEntity<?> adminCreate(HttpServletRequest request, @RequestBody Map<String, Object> body) {
        User admin = access.current(request);
        access.requireRole(admin, User.Role.ADMIN);
        access.universityId(admin);
        University university = universityRepository.findById(access.universityId(admin)).orElseThrow(() -> new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.FORBIDDEN, "University not found"));
        return createAccount(body, true, university);
    }
    @PostMapping("/login")
    public ResponseEntity<?> loginUser(@RequestBody Map<String, String> loginData) {
        String email = loginData.get("email");
        String password = loginData.get("password");
        if (email == null || password == null) {
            return ResponseEntity.status(401).body(Map.of("message", "Invalid email or password"));
        }
        Optional<User> optionalUser = userRepository.findByEmail(email.trim());
        if (optionalUser.isEmpty() || !passwordEncoder.matches(password, optionalUser.get().getPassword())) {
            return ResponseEntity.status(401).body(Map.of("message", "Invalid email or password"));
        }
        User user = optionalUser.get();
        if (user.getStatus() != User.Status.ACTIVE) {
            return ResponseEntity.status(403).body(Map.of("message", "Account is inactive"));
        }
        if (user.getRole() != User.Role.ADMIN && user.getUniversity() != null) {
            boolean maintenance = systemSettingRepository.findFirstByUniversity_Id(user.getUniversity().getId())
                .map(setting -> Boolean.TRUE.equals(setting.getMaintenanceMode()))
                .orElse(false);
            if (maintenance) {
                return ResponseEntity.status(403).body(Map.of("message", "System is under maintenance. Please try again later."));
            }
        }
        if (user.getRole() == User.Role.TEACHER && teacherRepository.findByUser_Id(user.getId()).isEmpty()) {
            Teacher teacher = new Teacher();
            teacher.setUser(user);
            teacherRepository.save(teacher);
        }
        if (user.getRole() == User.Role.STUDENT && studentRepository.findByUser_Id(user.getId()).isEmpty()) {
            Student student = new Student();
            student.setRollNo(nextRollNo());
            student.setUser(user);
            studentRepository.save(student);
        }
        Map<String, Object> response = userMap(user);
        response.put("message", "Login successful");
        response.put("token", jwtService.create(user));
        return ResponseEntity.ok(response);
    }
    private User freshUser(HttpServletRequest request) {
        User current = access.current(request);
        return userRepository.findWithUniversityById(current.getId())
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Unauthorized"));
    }
    @GetMapping("/me")
    public ResponseEntity<?> me(HttpServletRequest request) {
        return ResponseEntity.ok(userMap(freshUser(request)));
    }
    @PutMapping("/me")
    public ResponseEntity<?> updateMe(HttpServletRequest request, @RequestBody Map<String, Object> body) {
        User user = freshUser(request);
        String fullName = str(body.get("fullName"));
        String username = str(body.get("username"));
        if (fullName != null) user.setFullName(fullName);
        if (username != null && !username.equals(user.getUsername())) {
            if (userRepository.existsByUsername(username)) return bad("Username already exists");
            user.setUsername(username);
        }
        if (body.containsKey("profilePictureBase64")) {
            Object picture = body.get("profilePictureBase64");
            if (picture == null || picture.toString().isBlank()) {
                user.setProfilePictureBase64(null);
            } else if (picture.toString().length() > 2000000) {
                return bad("Profile picture is too large. Choose an image under 1.5 MB.");
            } else {
                user.setProfilePictureBase64(picture.toString().trim());
            }
        }
        return ResponseEntity.ok(userMap(userRepository.save(user)));
    }
    @PutMapping("/change-password")
    public ResponseEntity<?> changePassword(HttpServletRequest request, @RequestBody Map<String, String> body) {
        User user = freshUser(request);
        String current = body.get("currentPassword");
        String next = body.get("newPassword");
        if (current == null || next == null || next.length() < 6) return bad("New password must be at least 6 characters");
        if (!passwordEncoder.matches(current, user.getPassword())) return bad("Current password is incorrect");
        user.setPassword(passwordEncoder.encode(next));
        user.setMustChangePassword(false);
        user.setTokenVersion((user.getTokenVersion() == null ? 0 : user.getTokenVersion()) + 1);
        User saved = userRepository.save(user);
        return ResponseEntity.ok(Map.of("message", "Password changed", "token", jwtService.create(saved)));
    }
    @GetMapping
    public ResponseEntity<?> getAllUsers(HttpServletRequest request) {
        User admin = access.current(request);
        access.requireRole(admin, User.Role.ADMIN);
        return ResponseEntity.ok(userRepository.findByUniversity_Id(access.universityId(admin)).stream().map(u -> userMap(u, false)).toList());
    }
    @PutMapping("/{id}/status")
    public ResponseEntity<?> setStatus(HttpServletRequest request, @PathVariable Long id, @RequestBody Map<String, String> body) {
        User admin = access.current(request);
        access.requireRole(admin, User.Role.ADMIN);
        User target = userRepository.findById(id).orElse(null);
        if (target == null || !access.sameUniversity(admin, target.getUniversity() != null ? target.getUniversity().getId() : null)) {
            return ResponseEntity.status(404).body(Map.of("message", "User not found"));
        }
        User.Status status;
        try { status = User.Status.valueOf(String.valueOf(body.get("status")).toUpperCase()); }
        catch (Exception ex) { return bad("Invalid status"); }
        if (status == User.Status.INACTIVE) {
            if (target.getId().equals(admin.getId())) return bad("You cannot deactivate your own account");
            if (target.getRole() == User.Role.ADMIN && userRepository.countByUniversity_IdAndRoleAndStatus(access.universityId(admin), User.Role.ADMIN, User.Status.ACTIVE) <= 1) {
                return bad("Last active Admin cannot be deactivated");
            }
            target.setTokenVersion((target.getTokenVersion() == null ? 0 : target.getTokenVersion()) + 1);
        }
        target.setStatus(status);
        return ResponseEntity.ok(userMap(userRepository.save(target)));
    }
    @DeleteMapping("/{id}")
    public ResponseEntity<?> deleteUser(HttpServletRequest request, @PathVariable Long id) {
        User admin = access.current(request);
        access.requireRole(admin, User.Role.ADMIN);
        User target = userRepository.findById(id).orElse(null);
        if (target == null || !access.sameUniversity(admin, target.getUniversity() != null ? target.getUniversity().getId() : null)) {
            return ResponseEntity.status(404).body(Map.of("message", "User not found"));
        }
        if (target.getId().equals(admin.getId())) return bad("You cannot delete your own account");
        if (target.getRole() == User.Role.ADMIN && userRepository.countByUniversity_IdAndRoleAndStatus(access.universityId(admin), User.Role.ADMIN, User.Status.ACTIVE) <= 1) {
            return bad("Last active Admin cannot be deleted");
        }
        var studentRecord = studentRepository.findByUser_Id(id);
        if (studentRecord.isPresent() && attemptRepository.existsByRollNo(studentRecord.get().getRollNo())) {
            return bad("This student has exam history and cannot be deleted. Deactivate the account instead.");
        }
        var teacherRecord = teacherRepository.findByUser_Id(id);
        if (teacherRecord.isPresent() && (!examRepository.findByTeacher_TeacherId(teacherRecord.get().getTeacherId()).isEmpty()
                || !offeringRepository.findByTeacher_TeacherId(teacherRecord.get().getTeacherId()).isEmpty())) {
            return bad("This teacher has exams or course offerings and cannot be deleted. Deactivate the account instead.");
        }
        try {
            if (studentRecord.isPresent()) {
                enrollmentRepository.deleteAll(enrollmentRepository.findByRollNo(studentRecord.get().getRollNo()));
            }
            if (teacherRecord.isPresent()) {
                materialRepository.deleteAll(materialRepository.findByTeacherId(teacherRecord.get().getTeacherId()));
            }
            resultRepository.deleteAll(resultRepository.findByUserId(id));
            teacherRepository.findByUser_Id(id).ifPresent(teacherRepository::delete);
            studentRepository.findByUser_Id(id).ifPresent(studentRepository::delete);
            userRepository.deleteById(id);
            return ResponseEntity.ok(Map.of("message", "User deleted"));
        } catch (Exception ex) {
            return bad("User has academic records. Deactivate the account instead.");
        }
    }
}
