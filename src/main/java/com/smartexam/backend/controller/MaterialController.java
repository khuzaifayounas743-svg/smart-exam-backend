package com.smartexam.backend.controller;
import com.smartexam.backend.entity.*;
import com.smartexam.backend.repository.*;
import com.smartexam.backend.service.AccessService;
import com.smartexam.backend.service.ExamMaterialService;
import com.smartexam.backend.service.NotificationService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.MultipartFile;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.*;
@RestController
@Transactional
@RequestMapping("/api/materials")
@CrossOrigin(origins = "*")
public class MaterialController {
    private static final long MAX_FILE_SIZE = 25L * 1024L * 1024L;
    private static final Set<String> ALLOWED_EXTENSIONS = Set.of(
        "pdf", "doc", "docx", "ppt", "pptx", "xls", "xlsx", "txt", "zip", "png", "jpg", "jpeg");
    private final ExamMaterialRepository materials;
    private final CourseOfferingRepository offerings;
    private final ExamRepository exams;
    private final TeacherRepository teachers;
    private final AccessService access;
    private final ExamMaterialService materialService;
    private final NotificationService notificationService;
    public MaterialController(ExamMaterialRepository materials, CourseOfferingRepository offerings,
                              ExamRepository exams, TeacherRepository teachers, AccessService access,
                              ExamMaterialService materialService, NotificationService notificationService) {
        this.materials = materials;
        this.offerings = offerings;
        this.exams = exams;
        this.teachers = teachers;
        this.access = access;
        this.materialService = materialService;
        this.notificationService = notificationService;
    }
    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<?> maxUploadSize(MaxUploadSizeExceededException ex) {
        return ResponseEntity.badRequest().body(Map.of("message", "File is too large. Maximum size is 25 MB"));
    }
    private boolean isFile(ExamMaterial m) {
        return "FILE".equalsIgnoreCase(m.getMaterialType());
    }
    private Map<String, Object> toMap(ExamMaterial m) {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("id", m.getMaterialId());
        out.put("title", m.getTitle());
        out.put("description", m.getDescription());
        out.put("materialType", isFile(m) ? "FILE" : "LINK");
        out.put("link", isFile(m) ? null : m.getFilePath());
        out.put("fileName", m.getFileName());
        out.put("contentType", m.getContentType());
        out.put("fileSize", m.getFileSize());
        out.put("offeringId", m.getOfferingId());
        out.put("examId", m.getExamId());
        out.put("teacherId", m.getTeacherId());
        out.put("uploadedAt", m.getUploadedAt() != null ? m.getUploadedAt().toString() : null);
        if (m.getOfferingId() != null) {
            offerings.findById(m.getOfferingId()).ifPresent(o -> out.putAll(UniversityController.offeringMap(o)));
            out.put("id", m.getMaterialId());
            out.put("title", m.getTitle());
            out.put("description", m.getDescription());
            out.put("materialType", isFile(m) ? "FILE" : "LINK");
            out.put("link", isFile(m) ? null : m.getFilePath());
            out.put("fileName", m.getFileName());
            out.put("contentType", m.getContentType());
            out.put("fileSize", m.getFileSize());
            out.put("offeringId", m.getOfferingId());
            out.put("examId", m.getExamId());
            out.put("teacherId", m.getTeacherId());
            out.put("uploadedAt", m.getUploadedAt() != null ? m.getUploadedAt().toString() : null);
        }
        return out;
    }
    private boolean sameUniversity(User user, ExamMaterial material) {
        if (material.getOfferingId() != null) {
            CourseOffering offering = offerings.findById(material.getOfferingId()).orElse(null);
            return offering != null && access.sameUniversity(user, access.offeringUniversityId(offering));
        }
        Teacher teacher = material.getTeacherId() != null ? teachers.findById(material.getTeacherId()).orElse(null) : null;
        return teacher != null && teacher.getUser() != null
            && access.sameUniversity(user, teacher.getUser().getUniversity() != null ? teacher.getUser().getUniversity().getId() : null);
    }
    private List<Long> ownSectionOfferingIds(User user) {
        var student = access.student(user);
        if (student.getSection() == null) return List.of();
        Long sectionId = student.getSection().getId();
        return access.enrolledOfferingIds(user).stream()
            .filter(id -> offerings.findById(id)
                .map(o -> o.getSection() != null && sectionId.equals(o.getSection().getId()))
                .orElse(false))
            .toList();
    }
    private boolean canView(User user, ExamMaterial material) {
        if (!sameUniversity(user, material)) return false;
        if (user.getRole() == User.Role.ADMIN) return true;
        if (user.getRole() == User.Role.TEACHER) {
            return material.getTeacherId() != null
                && material.getTeacherId().equals(access.teacher(user).getTeacherId());
        }
        if (user.getRole() == User.Role.STUDENT) {
            return material.getOfferingId() != null
                && ownSectionOfferingIds(user).contains(material.getOfferingId());
        }
        return false;
    }
    @GetMapping
    public ResponseEntity<?> list(HttpServletRequest request) {
        User user = access.current(request);
        List<ExamMaterial> list;
        if (user.getRole() == User.Role.ADMIN) list = materials.findAllByOrderByUploadedAtDesc().stream().filter(m -> sameUniversity(user, m)).toList();
        else if (user.getRole() == User.Role.TEACHER) list = materials.findByTeacherIdOrderByUploadedAtDesc(access.teacher(user).getTeacherId());
        else {
            List<Long> ids = ownSectionOfferingIds(user);
            list = ids.isEmpty() ? List.of() : materials.findByOfferingIdInOrderByUploadedAtDesc(ids);
        }
        return ResponseEntity.ok(list.stream().map(this::toMap).toList());
    }
    @PostMapping
    public ResponseEntity<?> create(HttpServletRequest request, @RequestBody Map<String, Object> body) {
        User user = access.current(request);
        access.requireRole(user, User.Role.TEACHER);
        if (body.get("offeringId") == null) return ResponseEntity.badRequest().body(Map.of("message", "Offering is required"));
        CourseOffering offering = offerings.findById(Long.valueOf(body.get("offeringId").toString())).orElse(null);
        if (offering == null) return ResponseEntity.status(404).body(Map.of("message", "Offering not found"));
        access.requireOfferingOwner(user, offering);
        String title = body.get("title") == null ? null : body.get("title").toString().trim();
        String link = body.get("link") == null ? null : body.get("link").toString().trim();
        if (title == null || title.isBlank() || link == null || link.isBlank()) {
            return ResponseEntity.badRequest().body(Map.of("message", "Title and link are required"));
        }
        try {
            java.net.URI uri = java.net.URI.create(link);
            String scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase(Locale.ROOT);
            if (!scheme.equals("http") && !scheme.equals("https") || uri.getHost() == null || uri.getHost().isBlank()) {
                return ResponseEntity.badRequest().body(Map.of("message", "Link must be a valid http or https URL"));
            }
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.badRequest().body(Map.of("message", "Link must be a valid http or https URL"));
        }
        ExamMaterial material = new ExamMaterial();
        material.setOfferingId(offering.getId());
        material.setTeacherId(access.teacher(user).getTeacherId());
        material.setTitle(title);
        material.setDescription(body.get("description") == null ? null : body.get("description").toString());
        material.setMaterialType("LINK");
        material.setFileName(title);
        material.setStoredFileName(link);
        material.setFilePath(link);
        material.setContentType(null);
        material.setFileSize(null);
        if (body.get("examId") != null && !body.get("examId").toString().isBlank()) {
            Exam exam = exams.findById(Long.valueOf(body.get("examId").toString())).orElse(null);
            if (exam == null || exam.getOffering() == null || !exam.getOffering().getId().equals(offering.getId())) {
                return ResponseEntity.badRequest().body(Map.of("message", "Exam does not belong to this offering"));
            }
            material.setExamId(exam.getId());
        }
        ExamMaterial saved = materials.save(material);
        notificationService.notifyOfferingStudents(offering.getId(),
            "New helping material",
            "New helping material \"" + title + "\" has been uploaded for your class.",
            "MATERIAL_UPLOADED");
        return ResponseEntity.status(201).body(toMap(saved));
    }
    @PostMapping(value = "/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<?> upload(HttpServletRequest request,
                                    @RequestParam("offeringId") Long offeringId,
                                    @RequestParam("title") String title,
                                    @RequestParam(value = "description", required = false) String description,
                                    @RequestParam("file") MultipartFile file) {
        User user = access.current(request);
        access.requireRole(user, User.Role.TEACHER);
        CourseOffering offering = offerings.findById(offeringId).orElse(null);
        if (offering == null) return ResponseEntity.status(404).body(Map.of("message", "Offering not found"));
        access.requireOfferingOwner(user, offering);
        if (title == null || title.isBlank()) {
            return ResponseEntity.badRequest().body(Map.of("message", "Title is required"));
        }
        if (file == null || file.isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of("message", "Select a file to upload"));
        }
        if (file.getSize() > MAX_FILE_SIZE) {
            return ResponseEntity.badRequest().body(Map.of("message", "File is too large. Maximum size is 25 MB"));
        }
        String original = file.getOriginalFilename() == null ? "" : Paths.get(file.getOriginalFilename()).getFileName().toString();
        int dot = original.lastIndexOf('.');
        String extension = dot >= 0 && dot < original.length() - 1
            ? original.substring(dot + 1).toLowerCase(Locale.ROOT) : "";
        if (!ALLOWED_EXTENSIONS.contains(extension)) {
            return ResponseEntity.badRequest().body(Map.of("message",
                "This file type is not allowed. Allowed: pdf, doc, docx, ppt, pptx, xls, xlsx, txt, zip, png, jpg, jpeg"));
        }
        String storedFileName = UUID.randomUUID() + "." + extension;
        try {
            materialService.store(file, storedFileName);
        } catch (IOException ex) {
            return ResponseEntity.status(500).body(Map.of("message", "File could not be saved on the server: " + ex.getMessage()));
        }
        ExamMaterial material = new ExamMaterial();
        material.setOfferingId(offering.getId());
        material.setTeacherId(access.teacher(user).getTeacherId());
        material.setTitle(title.trim());
        material.setDescription(description);
        material.setMaterialType("FILE");
        material.setFileName(original);
        material.setStoredFileName(storedFileName);
        material.setFilePath(materialService.relativePath(storedFileName));
        String contentType = file.getContentType();
        material.setContentType(contentType == null || contentType.isBlank() ? MediaType.APPLICATION_OCTET_STREAM_VALUE : contentType);
        material.setFileSize(file.getSize());
        try {
            ExamMaterial saved = materials.save(material);
            notificationService.notifyOfferingStudents(offeringId,
                "New helping material",
                "New helping material \"" + title.trim() + "\" has been uploaded for your class.",
                "MATERIAL_UPLOADED");
            return ResponseEntity.status(201).body(toMap(saved));
        } catch (RuntimeException ex) {
            materialService.deleteStored(storedFileName);
            throw ex;
        }
    }
    @GetMapping("/{id}/download")
    public ResponseEntity<?> download(HttpServletRequest request, @PathVariable Long id) {
        User user = access.current(request);
        ExamMaterial material = materials.findById(id).orElse(null);
        if (material == null || !canView(user, material)) {
            return ResponseEntity.status(404).body(Map.of("message", "Material not found"));
        }
        if (!isFile(material)) {
            return ResponseEntity.badRequest().body(Map.of("message", "This material is a link, there is no file to download"));
        }
        Path path;
        try {
            path = materialService.resolveStored(material.getStoredFileName());
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.status(404).body(Map.of("message", "Uploaded file is missing on the server"));
        }
        if (!Files.isRegularFile(path)) {
            return ResponseEntity.status(404).body(Map.of("message", "Uploaded file is missing on the server"));
        }
        MediaType mediaType;
        try {
            mediaType = material.getContentType() == null || material.getContentType().isBlank()
                ? MediaType.APPLICATION_OCTET_STREAM : MediaType.parseMediaType(material.getContentType());
        } catch (Exception ex) {
            mediaType = MediaType.APPLICATION_OCTET_STREAM;
        }
        String downloadName = material.getFileName() == null || material.getFileName().isBlank()
            ? material.getStoredFileName() : material.getFileName();
        Resource resource = new FileSystemResource(path);
        return ResponseEntity.ok()
            .contentType(mediaType)
            .header(HttpHeaders.CONTENT_DISPOSITION,
                ContentDisposition.attachment().filename(downloadName, StandardCharsets.UTF_8).build().toString())
            .body(resource);
    }
    @DeleteMapping("/{id}")
    public ResponseEntity<?> delete(HttpServletRequest request, @PathVariable Long id) {
        User user = access.current(request);
        ExamMaterial material = materials.findById(id).orElse(null);
        if (material == null || !sameUniversity(user, material)) return ResponseEntity.status(404).body(Map.of("message", "Material not found"));
        if (user.getRole() != User.Role.ADMIN) {
            access.requireRole(user, User.Role.TEACHER);
            if (!material.getTeacherId().equals(access.teacher(user).getTeacherId())) {
                return ResponseEntity.status(403).body(Map.of("message", "Forbidden"));
            }
        }
        boolean fileType = isFile(material);
        String storedFileName = material.getStoredFileName();
        materials.deleteById(id);
        if (fileType) materialService.deleteStored(storedFileName);
        return ResponseEntity.ok(Map.of("message", "Deleted"));
    }
}
