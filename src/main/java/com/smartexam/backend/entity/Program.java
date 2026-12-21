package com.smartexam.backend.entity;
import jakarta.persistence.*;
@Entity
@Table(name = "program")
public class Program {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "program_id")
    private Long id;
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "department_id")
    private Department department;
    public Department getDepartment() { return department; }
    public void setDepartment(Department department) { this.department = department; }
    @Column(name = "code", nullable = false, length = 20)
    private String code;
    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }
    @Column(name = "name", nullable = false, length = 150)
    private String name;
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    @Column(name = "duration_semesters")
    private Integer durationSemesters;
    public Integer getDurationSemesters() { return durationSemesters; }
    public void setDurationSemesters(Integer durationSemesters) { this.durationSemesters = durationSemesters; }
    @Column(name = "status")
    private String status;
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
}
