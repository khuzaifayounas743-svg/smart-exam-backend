package com.smartexam.backend.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "exam_attempt_start", uniqueConstraints = @UniqueConstraint(name = "uq_attempt_start_exam_roll", columnNames = {"exam_id", "roll_no"}))
public class ExamAttemptStart {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "attempt_start_id")
    private Long id;

    @Column(name = "exam_id", nullable = false)
    private Long examId;

    @Column(name = "roll_no", nullable = false)
    private Integer rollNo;

    @Column(name = "started_at", nullable = false)
    private LocalDateTime startedAt;

    public ExamAttemptStart() {}
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getExamId() { return examId; }
    public void setExamId(Long examId) { this.examId = examId; }
    public Integer getRollNo() { return rollNo; }
    public void setRollNo(Integer rollNo) { this.rollNo = rollNo; }
    public LocalDateTime getStartedAt() { return startedAt; }
    public void setStartedAt(LocalDateTime startedAt) { this.startedAt = startedAt; }
}
