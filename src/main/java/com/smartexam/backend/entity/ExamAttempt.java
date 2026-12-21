package com.smartexam.backend.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "attempt")
public class ExamAttempt {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "attempt_id")
    private Long id;

    @Column(name = "roll_no", nullable = false)
    private Integer rollNo;

    @Column(name = "exam_id", nullable = false)
    private Long examId;

    @Column(name = "attempt_end")
    private LocalDateTime attemptEnd;

    @Column(name = "status")
    private String status = "IN_PROGRESS";

    @Column(name = "raw_score", precision = 8, scale = 2)
    private BigDecimal rawScore = BigDecimal.ZERO;

    public ExamAttempt() {}
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Integer getRollNo() { return rollNo; }
    public void setRollNo(Integer rollNo) { this.rollNo = rollNo; }
    public Long getExamId() { return examId; }
    public void setExamId(Long examId) { this.examId = examId; }
    public LocalDateTime getAttemptEnd() { return attemptEnd; }
    public void setAttemptEnd(LocalDateTime attemptEnd) { this.attemptEnd = attemptEnd; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public BigDecimal getRawScore() { return rawScore; }
    public void setRawScore(BigDecimal rawScore) { this.rawScore = rawScore; }
}
