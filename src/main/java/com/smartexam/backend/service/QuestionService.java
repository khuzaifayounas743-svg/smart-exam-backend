package com.smartexam.backend.service;

import com.smartexam.backend.entity.Exam;
import com.smartexam.backend.entity.Question;
import com.smartexam.backend.repository.QuestionRepository;
import com.smartexam.backend.repository.ExamRepository;
import com.smartexam.backend.repository.ExamAttemptRepository;
import org.springframework.stereotype.Service;
import java.math.BigDecimal;
import java.util.List;

@Service
public class QuestionService {
    private final QuestionRepository questionRepository;
    private final ExamRepository examRepository;
    private final ExamAttemptRepository examAttemptRepository;

    public QuestionService(QuestionRepository questionRepository, ExamRepository examRepository, ExamAttemptRepository examAttemptRepository) {
        this.questionRepository = questionRepository;
        this.examRepository = examRepository;
        this.examAttemptRepository = examAttemptRepository;
    }

    public List<Question> getAllQuestions(Long universityId) {
        return questionRepository.findAll().stream()
            .filter(q -> q.getExam() != null && q.getExam().getOffering() != null
                && q.getExam().getOffering().getSection() != null
                && q.getExam().getOffering().getSection().getProgram() != null
                && q.getExam().getOffering().getSection().getProgram().getDepartment() != null
                && q.getExam().getOffering().getSection().getProgram().getDepartment().getUniversity() != null
                && universityId != null
                && universityId.equals(q.getExam().getOffering().getSection().getProgram().getDepartment().getUniversity().getId()))
            .toList();
    }

    public List<Question> getQuestionsByExam(Long examId) {
        return questionRepository.findByExam_Id(examId);
    }

    public Question getQuestionById(Long id) {
        return questionRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Question not found"));
    }

    private void requireMarksWithinTotal(Exam exam, BigDecimal newMarks, Long excludeQuestionId) {
        if (newMarks == null || newMarks.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Question marks must be greater than zero");
        }
        if (exam.getTotalMarks() == null) return;
        BigDecimal current = BigDecimal.ZERO;
        for (Question existing : questionRepository.findByExam_Id(exam.getId())) {
            if (excludeQuestionId != null && excludeQuestionId.equals(existing.getId())) continue;
            if (existing.getQuestionMarks() != null) current = current.add(existing.getQuestionMarks());
        }
        if (current.add(newMarks).compareTo(exam.getTotalMarks()) > 0) {
            BigDecimal remaining = exam.getTotalMarks().subtract(current);
            if (remaining.compareTo(BigDecimal.ZERO) < 0) remaining = BigDecimal.ZERO;
            throw new IllegalArgumentException("Question marks exceed the exam total. Exam total is "
                + exam.getTotalMarks().stripTrailingZeros().toPlainString()
                + ", already added " + current.stripTrailingZeros().toPlainString()
                + ", remaining " + remaining.stripTrailingZeros().toPlainString() + ".");
        }
    }

    private void requireEditable(Exam exam) {
        if (examAttemptRepository.existsByExamId(exam.getId())) {
            throw new IllegalArgumentException("Students have already attempted this exam, so its questions cannot be changed.");
        }
        if (exam.getStatus() == Exam.ExamStatus.PUBLISHED) {
            throw new IllegalArgumentException("Exam is published. Unpublish it before changing questions.");
        }
    }
    private boolean blank(String value) {
        return value == null || value.isBlank();
    }
    private void validateQuestion(Question question) {
        if (blank(question.getQuestionText())) {
            throw new IllegalArgumentException("Question text is required");
        }
        if (question.getQuestionMarks() == null || question.getQuestionMarks().compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Question marks must be greater than zero");
        }
        Question.QuestionType type = question.getQuestionType() != null
            ? question.getQuestionType() : Question.QuestionType.MCQ;
        if (type == Question.QuestionType.MCQ) {
            if (blank(question.getOptionA()) || blank(question.getOptionB())
                    || blank(question.getOptionC()) || blank(question.getOptionD())) {
                throw new IllegalArgumentException("MCQ must have all four options");
            }
            if (question.getCorrectOption() == null) {
                throw new IllegalArgumentException("MCQ correct option is required");
            }
        } else if (type == Question.QuestionType.TRUE_FALSE) {
            if (question.getCorrectOption() != Question.CorrectOption.A
                    && question.getCorrectOption() != Question.CorrectOption.B) {
                throw new IllegalArgumentException("True/False correct option must be A (True) or B (False)");
            }
        } else if (blank(question.getCorrectAnswer())) {
            throw new IllegalArgumentException("Model answer is required for written questions");
        }
    }

    public Question addQuestion(Question question) {
        question.setId(null);
        validateQuestion(question);
        if (question.getExam() == null || question.getExam().getId() == null) {
            throw new IllegalArgumentException("Exam id is required");
        }
        Exam exam = examRepository.findById(question.getExam().getId())
                .orElseThrow(() -> new IllegalArgumentException("Exam not found"));
        requireEditable(exam);
        requireMarksWithinTotal(exam, question.getQuestionMarks(), null);
        question.setExam(exam);

        normaliseByType(question);
        return questionRepository.save(question);
    }

    public Question updateQuestion(Long id, Question updatedQuestion) {
        return questionRepository.findById(id).map(question -> {
            Exam exam = examRepository.findById(question.getExam().getId())
                    .orElseThrow(() -> new IllegalArgumentException("Exam not found"));
            requireEditable(exam);
            validateQuestion(updatedQuestion);
            requireMarksWithinTotal(exam, updatedQuestion.getQuestionMarks(), id);
            question.setQuestionText(updatedQuestion.getQuestionText());
            question.setQuestionType(updatedQuestion.getQuestionType());
            question.setOptionA(updatedQuestion.getOptionA());
            question.setOptionB(updatedQuestion.getOptionB());
            question.setOptionC(updatedQuestion.getOptionC());
            question.setOptionD(updatedQuestion.getOptionD());
            question.setCorrectOption(updatedQuestion.getCorrectOption());
            question.setCorrectAnswer(updatedQuestion.getCorrectAnswer());
            question.setQuestionMarks(updatedQuestion.getQuestionMarks());
            normaliseByType(question);
            return questionRepository.save(question);
        }).orElseThrow(() -> new IllegalArgumentException("Question not found"));
    }

    public void deleteQuestion(Long id) {
        Question question = questionRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Question not found"));
        Exam exam = examRepository.findById(question.getExam().getId())
                .orElseThrow(() -> new IllegalArgumentException("Exam not found"));
        requireEditable(exam);
        questionRepository.deleteById(id);
    }

    private void normaliseByType(Question question) {
        if (question.getQuestionType() == null) {
            question.setQuestionType(Question.QuestionType.MCQ);
        }
        switch (question.getQuestionType()) {
            case TRUE_FALSE:
                question.setOptionA("True");
                question.setOptionB("False");
                question.setOptionC(null);
                question.setOptionD(null);
                question.setCorrectAnswer(null);
                break;
            case SHORT_ANSWER:
            case DESCRIPTIVE:
                question.setOptionA(null);
                question.setOptionB(null);
                question.setOptionC(null);
                question.setOptionD(null);
                question.setCorrectOption(null);
                break;
            case MCQ:
            default:
                question.setCorrectAnswer(null);
                break;
        }
    }
}
