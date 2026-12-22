package com.smartexam.backend.service;

import com.smartexam.backend.entity.SystemSetting;
import com.smartexam.backend.entity.University;
import com.smartexam.backend.repository.SystemSettingRepository;
import org.springframework.stereotype.Service;
import java.util.List;

@Service
public class SystemSettingService {
    private final SystemSettingRepository repository;

    public SystemSettingService(SystemSettingRepository repository) {
        this.repository = repository;
    }

    public SystemSetting getSettings() {
        SystemSetting settings = repository.findFirstByUniversityIsNull().orElseGet(() -> {
            List<SystemSetting> existing = repository.findAll();
            if (!existing.isEmpty()) return existing.get(0);
            SystemSetting defaultSettings = new SystemSetting();
            defaultSettings.setSystemName("Smart Exam System");
            defaultSettings.setDefaultExamDuration(60);
            defaultSettings.setPassingMarks(40);
            defaultSettings.setMaintenanceMode(false);
            return repository.save(defaultSettings);
        });
        String envKey = System.getenv("SMART_EXAM_ADMIN_SECRET_KEY");
        boolean keyMissing = settings.getAdminSecretKey() == null || settings.getAdminSecretKey().isBlank();
        if (settings.getUniversity() == null && keyMissing && envKey != null && !envKey.isBlank()) {
            settings.setAdminSecretKey(envKey.trim());
            return repository.save(settings);
        }
        return settings;
    }

    public SystemSetting getSettingsForUniversity(University university) {
        if (university == null || university.getId() == null) return getSettings();
        return repository.findFirstByUniversity_Id(university.getId()).orElseGet(() -> {
            SystemSetting global = getSettings();
            SystemSetting settings = new SystemSetting();
            settings.setUniversity(university);
            settings.setSystemName(university.getName() != null ? university.getName() : "Smart Exam System");
            settings.setAdminEmail(global.getAdminEmail());
            settings.setDefaultExamDuration(global.getDefaultExamDuration() != null ? global.getDefaultExamDuration() : 60);
            settings.setPassingMarks(global.getPassingMarks() != null ? global.getPassingMarks() : 40);
            settings.setMaintenanceMode(false);
            return repository.save(settings);
        });
    }

    public List<SystemSetting> getAllSettings(Long universityId) {
        return repository.findFirstByUniversity_Id(universityId).map(List::of).orElseGet(List::of);
    }

    public SystemSetting saveSettings(SystemSetting setting) {
        return repository.save(setting);
    }
}
