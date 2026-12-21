package com.smartexam.backend.dto;

import java.util.Map;

public class ExamSubmissionRequest {
    private Long examId;
    private Long studentId;
    private Map<Long, String> answers;

    public ExamSubmissionRequest() {}

    public Long getExamId() { return examId; }
    public void setExamId(Long examId) { this.examId = examId; }

    public Long getStudentId() { return studentId; }
    public void setStudentId(Long studentId) { this.studentId = studentId; }

    public Map<Long, String> getAnswers() { return answers; }
    public void setAnswers(Map<Long, String> answers) { this.answers = answers; }
}
