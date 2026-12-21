package com.smartexam.backend.controller;
import com.smartexam.backend.entity.SystemSetting;
import com.smartexam.backend.entity.User;
import com.smartexam.backend.service.AccessService;
import com.smartexam.backend.service.SystemSettingService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.transaction.annotation.Transactional;
import java.util.LinkedHashMap;
import java.util.Map;
@RestController
@Transactional
@RequestMapping("/api/settings")
@CrossOrigin(origins = "*")
public class SettingsController {
    private final SystemSettingService settingsService;
    private final AccessService access;
    public SettingsController(SystemSettingService settingsService, AccessService access) {
        this.settingsService = settingsService;
        this.access = access;
    }
    private Map<String, Object> toMap(SystemSetting s) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", s.getId());
        m.put("systemName", s.getSystemName());
        m.put("adminEmail", s.getAdminEmail());
        m.put("defaultExamDuration", s.getDefaultExamDuration());
        m.put("passingMarks", s.getPassingMarks());
        m.put("maintenanceMode", Boolean.TRUE.equals(s.getMaintenanceMode()));
        m.put("universityId", s.getUniversity() != null ? s.getUniversity().getId() : null);
        m.put("universityName", s.getUniversity() != null ? s.getUniversity().getName() : null);
        return m;
    }
    @GetMapping
    public ResponseEntity<?> get(HttpServletRequest request) {
        User user = access.current(request);
        access.universityId(user);
        return ResponseEntity.ok(toMap(settingsService.getSettingsForUniversity(user.getUniversity())));
    }
    @PutMapping
    public ResponseEntity<?> update(HttpServletRequest request, @RequestBody Map<String, Object> body) {
        User user = access.current(request);
        access.requireRole(user, User.Role.ADMIN);
        access.universityId(user);
        SystemSetting s = settingsService.getSettingsForUniversity(user.getUniversity());
        if (body.get("systemName") != null) s.setSystemName(body.get("systemName").toString().trim());
        if (body.containsKey("adminEmail")) s.setAdminEmail(body.get("adminEmail") == null ? null : body.get("adminEmail").toString().trim());
        if (body.get("defaultExamDuration") != null) s.setDefaultExamDuration(Integer.valueOf(body.get("defaultExamDuration").toString()));
        if (body.get("passingMarks") != null) s.setPassingMarks(Integer.valueOf(body.get("passingMarks").toString()));
        if (body.get("maintenanceMode") != null) s.setMaintenanceMode(Boolean.valueOf(body.get("maintenanceMode").toString()));
        return ResponseEntity.ok(toMap(settingsService.saveSettings(s)));
    }
}
