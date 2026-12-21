package com.smartexam.backend.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;

@Entity
@Table(name = "question_attempt")
public class QuestionAttempt {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "question_attempt_id")
    private Long id;

    @Column(name = "attempt_id", nullable = false)
    private Long attemptId;

    @Column(name = "question_id", nullable = false)
    private Long questionId;

    @Column(name = "selected_option")
    private String selectedOption;

    @Column(name = "is_correct")
    private Boolean isCorrect = false;

    @Column(name = "question_marks", precision = 6, scale = 2)
    private BigDecimal questionMarks = BigDecimal.ZERO;

    @Column(name = "written_answer", columnDefinition = "TEXT")
    private String writtenAnswer;
    @Column(name = "awarded_marks", precision = 6, scale = 2)
    private BigDecimal awardedMarks;
    @Column(name = "marking_status", length = 20)
    private String markingStatus = "AUTO";
    public String getWrittenAnswer() { return writtenAnswer; }
    public void setWrittenAnswer(String writtenAnswer) { this.writtenAnswer = writtenAnswer; }
    public BigDecimal getAwardedMarks() { return awardedMarks; }
    public void setAwardedMarks(BigDecimal awardedMarks) { this.awardedMarks = awardedMarks; }
    public String getMarkingStatus() { return markingStatus; }
    public void setMarkingStatus(String markingStatus) { this.markingStatus = markingStatus; }
    public QuestionAttempt() {}
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getAttemptId() { return attemptId; }
    public void setAttemptId(Long attemptId) { this.attemptId = attemptId; }
    public Long getQuestionId() { return questionId; }
    public void setQuestionId(Long questionId) { this.questionId = questionId; }
    public String getSelectedOption() { return selectedOption; }
    public void setSelectedOption(String selectedOption) { this.selectedOption = selectedOption; }
    public Boolean getIsCorrect() { return isCorrect; }
    public void setIsCorrect(Boolean isCorrect) { this.isCorrect = isCorrect; }
    public BigDecimal getQuestionMarks() { return questionMarks; }
    public void setQuestionMarks(BigDecimal questionMarks) { this.questionMarks = questionMarks; }
}
