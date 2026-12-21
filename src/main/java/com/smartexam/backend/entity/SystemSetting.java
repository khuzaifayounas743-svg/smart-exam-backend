package com.smartexam.backend.entity;

import jakarta.persistence.*;

@Entity
@Table(name = "system_settings")
public class SystemSetting {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "admin_secret_key")
    private String adminSecretKey;

    public String getAdminSecretKey() {
        return adminSecretKey;
    }

    public void setAdminSecretKey(String adminSecretKey) {
        this.adminSecretKey = adminSecretKey;
    }

    @Column(name = "system_name", nullable = false)
    private String systemName;

    @Column(name = "admin_email")
    private String adminEmail;

    @Column(name = "default_exam_duration")
    private Integer defaultExamDuration;

    @Column(name = "passing_marks")
    private Integer passingMarks;

    @Column(name = "maintenance_mode")
    private Boolean maintenanceMode;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "university_id")
    private University university;

    public SystemSetting() {}
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getSystemName() { return systemName; }
    public void setSystemName(String systemName) { this.systemName = systemName; }
    public String getAdminEmail() { return adminEmail; }
    public void setAdminEmail(String adminEmail) { this.adminEmail = adminEmail; }
    public Integer getDefaultExamDuration() { return defaultExamDuration; }
    public void setDefaultExamDuration(Integer defaultExamDuration) { this.defaultExamDuration = defaultExamDuration; }
    public Integer getPassingMarks() { return passingMarks; }
    public void setPassingMarks(Integer passingMarks) { this.passingMarks = passingMarks; }
    public University getUniversity() { return university; }
    public void setUniversity(University university) { this.university = university; }
    public Boolean getMaintenanceMode() { return maintenanceMode; }
    public void setMaintenanceMode(Boolean maintenanceMode) { this.maintenanceMode = maintenanceMode; }
}
