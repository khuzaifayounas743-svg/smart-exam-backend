package com.smartexam.backend.entity;
import jakarta.persistence.*;
@Entity
@Table(name = "academic_term")
public class AcademicTerm {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "term_id")
    private Long id;
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    @Column(name = "name", nullable = false, length = 50)
    private String name;
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    @Column(name = "start_date")
    private java.time.LocalDate startDate;
    public java.time.LocalDate getStartDate() { return startDate; }
    public void setStartDate(java.time.LocalDate startDate) { this.startDate = startDate; }
    @Column(name = "end_date")
    private java.time.LocalDate endDate;
    public java.time.LocalDate getEndDate() { return endDate; }
    public void setEndDate(java.time.LocalDate endDate) { this.endDate = endDate; }
    @Column(name = "is_current")
    private Boolean current;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "university_id")
    private University university;
    public University getUniversity() { return university; }
    public void setUniversity(University university) { this.university = university; }
    public Boolean getCurrent() { return current; }
    public void setCurrent(Boolean current) { this.current = current; }
}
