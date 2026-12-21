package com.smartexam.backend.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;

@Entity
@Table(name = "exam")
public class Exam {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "exam_id")
    private Long id;

    @Column(name = "title", nullable = false, length = 150)
    private String title;

    @Column(name = "subject", nullable = false, length = 100)
    private String subject;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "course_id", nullable = false)
    private Course course;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "teacher_id", nullable = false)
    private Teacher teacher;

    @Column(name = "duration_minutes", nullable = false)
    private Integer durationMinutes;

    @Column(name = "total_marks", nullable = false, precision = 8, scale = 2)
    private BigDecimal totalMarks;

    @Column(name = "pass_marks", nullable = false, precision = 8, scale = 2)
    private BigDecimal passMarks;

    @Enumerated(EnumType.STRING)
    @Column(name = "status")
    private ExamStatus status = ExamStatus.DRAFT;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "offering_id")
    private CourseOffering offering;
    @Column(name = "exam_type", length = 20)
    private String examType = "OTHER";
    @Column(name = "starting_time")
    private java.time.LocalDateTime startingTime;
    @Column(name = "end_time")
    private java.time.LocalDateTime endTime;
    @Column(name = "results_released")
    private Boolean resultsReleased;
    @Column(name = "negative_marking_per_wrong", precision = 8, scale = 2)
    private BigDecimal negativeMarkingPerWrong = BigDecimal.ZERO;
    public CourseOffering getOffering() { return offering; }
    public void setOffering(CourseOffering offering) { this.offering = offering; }
    public String getExamType() { return examType; }
    public void setExamType(String examType) { this.examType = examType; }
    public java.time.LocalDateTime getStartingTime() { return startingTime; }
    public void setStartingTime(java.time.LocalDateTime startingTime) { this.startingTime = startingTime; }
    public java.time.LocalDateTime getEndTime() { return endTime; }
    public void setEndTime(java.time.LocalDateTime endTime) { this.endTime = endTime; }
    public Boolean getResultsReleased() { return resultsReleased; }
    public void setResultsReleased(Boolean resultsReleased) { this.resultsReleased = resultsReleased; }
    public boolean isResultsReleasedEffective() { return resultsReleased == null || resultsReleased; }
    public BigDecimal getNegativeMarkingPerWrong() { return negativeMarkingPerWrong; }
    public void setNegativeMarkingPerWrong(BigDecimal negativeMarkingPerWrong) { this.negativeMarkingPerWrong = negativeMarkingPerWrong; }
    public enum ExamStatus { DRAFT, PUBLISHED, COMPLETED, CANCELLED }

    public Exam() {}
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getSubject() { return subject; }
    public void setSubject(String subject) { this.subject = subject; }
    public Course getCourse() { return course; }
    public void setCourse(Course course) { this.course = course; }
    public Teacher getTeacher() { return teacher; }
    public void setTeacher(Teacher teacher) { this.teacher = teacher; }
    public Integer getDurationMinutes() { return durationMinutes; }
    public void setDurationMinutes(Integer durationMinutes) { this.durationMinutes = durationMinutes; }
    public BigDecimal getTotalMarks() { return totalMarks; }
    public void setTotalMarks(BigDecimal totalMarks) { this.totalMarks = totalMarks; }
    public BigDecimal getPassMarks() { return passMarks; }
    public void setPassMarks(BigDecimal passMarks) { this.passMarks = passMarks; }
    public ExamStatus getStatus() { return status; }
    public void setStatus(ExamStatus status) { this.status = status; }
}
