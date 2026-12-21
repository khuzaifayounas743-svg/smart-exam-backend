package com.smartexam.backend.repository;
import java.math.BigDecimal;
import java.time.LocalDateTime;
public interface StudentResultView {
    Long getAttemptId();
    Long getExamId();
    String getExamTitle();
    Long getStudentId();
    String getStudentName();
    String getStudentEmail();
    BigDecimal getObtainedMarks();
    BigDecimal getTotalMarks();
    BigDecimal getPercentage();
    String getGrade();
    String getResultStatus();
    String getStatus();
    String getEvaluationStatus();
    LocalDateTime getSubmittedAt();
}
