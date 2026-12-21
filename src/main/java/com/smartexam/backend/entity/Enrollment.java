package com.smartexam.backend.entity;
import jakarta.persistence.*;
@Entity
@Table(name = "enrollment")
public class Enrollment {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "enroll_id")
    private Long id;
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    @Column(name = "roll_no", nullable = false)
    private Integer rollNo;
    public Integer getRollNo() { return rollNo; }
    public void setRollNo(Integer rollNo) { this.rollNo = rollNo; }
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "course_id")
    private Course course;
    public Course getCourse() { return course; }
    public void setCourse(Course course) { this.course = course; }
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "offering_id")
    private CourseOffering offering;
    public CourseOffering getOffering() { return offering; }
    public void setOffering(CourseOffering offering) { this.offering = offering; }
    @Column(name = "enrollment_date")
    private java.time.LocalDate enrollmentDate;
    public java.time.LocalDate getEnrollmentDate() { return enrollmentDate; }
    public void setEnrollmentDate(java.time.LocalDate enrollmentDate) { this.enrollmentDate = enrollmentDate; }
    @Column(name = "status")
    private String status;
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
}
