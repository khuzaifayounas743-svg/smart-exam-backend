package com.smartexam.backend.dto;

import java.math.BigDecimal;

public class StudentExamQuestion {
    private Long id;
    private String questionText;
    private String optionA;
    private String optionB;
    private String optionC;
    private String optionD;
    private BigDecimal marks;
    private String questionType;

    public StudentExamQuestion(Long id, String questionText, String optionA, String optionB, String optionC, String optionD, BigDecimal marks, String questionType) {
        this.id = id;
        this.questionText = questionText;
        this.optionA = optionA;
        this.optionB = optionB;
        this.optionC = optionC;
        this.optionD = optionD;
        this.marks = marks;
        this.questionType = questionType;
    }

    public Long getId() { return id; }
    public String getQuestionText() { return questionText; }
    public String getOptionA() { return optionA; }
    public String getOptionB() { return optionB; }
    public String getOptionC() { return optionC; }
    public String getOptionD() { return optionD; }
    public BigDecimal getMarks() { return marks; }
    public String getQuestionType() { return questionType; }
}
