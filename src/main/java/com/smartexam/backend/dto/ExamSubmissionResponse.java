package com.smartexam.backend.dto;

import java.math.BigDecimal;

public class ExamSubmissionResponse {
    private Long attemptId;
    private Long examId;
    private BigDecimal obtainedMarks;
    private BigDecimal totalMarks;
    private BigDecimal percentage;
    private String status;
    private String grade;
    private String resultStatus;
    private String message;

    public ExamSubmissionResponse(Long attemptId, Long examId, BigDecimal obtainedMarks, BigDecimal totalMarks, BigDecimal percentage, String status, String grade, String resultStatus, String message) {
        this.attemptId = attemptId;
        this.examId = examId;
        this.obtainedMarks = obtainedMarks;
        this.totalMarks = totalMarks;
        this.percentage = percentage;
        this.status = status;
        this.grade = grade;
        this.resultStatus = resultStatus;
        this.message = message;
    }

    public Long getAttemptId() { return attemptId; }
    public Long getExamId() { return examId; }
    public BigDecimal getObtainedMarks() { return obtainedMarks; }
    public BigDecimal getTotalMarks() { return totalMarks; }
    public BigDecimal getPercentage() { return percentage; }
    public String getStatus() { return status; }
    public String getGrade() { return grade; }
    public String getResultStatus() { return resultStatus; }
    public String getMessage() { return message; }
}
