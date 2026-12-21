package com.smartexam.backend.entity;
import jakarta.persistence.*;
@Entity
@Table(name = "department")
public class Department {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "department_id")
    private Long id;
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    @Column(name = "code", nullable = false, length = 20)
    private String code;
    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }
    @Column(name = "name", nullable = false, length = 150)
    private String name;
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    @Column(name = "status")
    private String status;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "university_id")
    private University university;
    public University getUniversity() { return university; }
    public void setUniversity(University university) { this.university = university; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
}
