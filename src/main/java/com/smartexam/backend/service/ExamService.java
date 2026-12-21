package com.smartexam.backend.service;

import com.smartexam.backend.entity.Course;
import com.smartexam.backend.entity.Exam;
import com.smartexam.backend.entity.Question;
import com.smartexam.backend.entity.Teacher;
import com.smartexam.backend.repository.CourseRepository;
import com.smartexam.backend.repository.ExamAttemptRepository;
import com.smartexam.backend.repository.ExamRepository;
import com.smartexam.backend.repository.QuestionRepository;
import com.smartexam.backend.repository.TeacherRepository;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.List;

@Service
public class ExamService {
    private final ExamRepository examRepository;
    private final CourseRepository courseRepository;
    private final TeacherRepository teacherRepository;
    private final QuestionRepository questionRepository;
    private final ExamAttemptRepository examAttemptRepository;

    public ExamService(ExamRepository examRepository,
                       CourseRepository courseRepository,
                       TeacherRepository teacherRepository,
                       QuestionRepository questionRepository,
                       ExamAttemptRepository examAttemptRepository) {
        this.examRepository = examRepository;
        this.courseRepository = courseRepository;
        this.teacherRepository = teacherRepository;
        this.questionRepository = questionRepository;
        this.examAttemptRepository = examAttemptRepository;
    }

    public List<Exam> getAllExams(Long universityId) {
        return examRepository.findByOffering_Section_Program_Department_University_Id(universityId);
    }

    public List<Exam> getPublishedExams(Long universityId) {
        return examRepository.findByOffering_Section_Program_Department_University_IdAndStatus(universityId, Exam.ExamStatus.PUBLISHED);
    }

    public List<Exam> getExamsByTeacher(Long teacherId) {
        return examRepository.findByTeacher_TeacherId(teacherId);
    }

    public long countQuestions(Long examId) {
        return questionRepository.findByExam_Id(examId).size();
    }

    public BigDecimal sumQuestionMarks(Long examId) {
        BigDecimal sum = BigDecimal.ZERO;
        for (Question q : questionRepository.findByExam_Id(examId)) {
            if (q.getQuestionMarks() != null) {
                sum = sum.add(q.getQuestionMarks());
            }
        }
        return sum;
    }

    public void validateExam(Exam exam) {
        if (exam.getTitle() == null || exam.getTitle().isBlank()) {
            throw new IllegalArgumentException("Exam title is required");
        }
        if (exam.getDurationMinutes() == null || exam.getDurationMinutes() <= 0) {
            throw new IllegalArgumentException("Exam duration must be greater than zero minutes");
        }
        if (exam.getTotalMarks() == null || exam.getTotalMarks().compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Exam total marks must be greater than zero");
        }
        if (exam.getPassMarks() == null || exam.getPassMarks().compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("Pass marks cannot be negative");
        }
        if (exam.getPassMarks().compareTo(exam.getTotalMarks()) > 0) {
            throw new IllegalArgumentException("Pass marks cannot be greater than total marks");
        }
        if (exam.getNegativeMarkingPerWrong() != null
                && (exam.getNegativeMarkingPerWrong().compareTo(BigDecimal.ZERO) < 0
                || exam.getNegativeMarkingPerWrong().compareTo(exam.getTotalMarks()) > 0)) {
            throw new IllegalArgumentException("Negative marks per wrong answer must be between 0 and the total marks");
        }
        if ((exam.getStartingTime() == null) != (exam.getEndTime() == null)) {
            throw new IllegalArgumentException("Both exam start date/time and end date/time are required");
        }
        if (exam.getStartingTime() != null && exam.getEndTime() != null) {
            if (!exam.getEndTime().isAfter(exam.getStartingTime())) {
                throw new IllegalArgumentException("Exam end date/time must be after the start date/time");
            }
            long windowMinutes = Duration.between(exam.getStartingTime(), exam.getEndTime()).toMinutes();
            if (windowMinutes != exam.getDurationMinutes()) {
                throw new IllegalArgumentException("Exam window must be exactly "
                    + exam.getDurationMinutes() + " minutes (the exam duration). Your selected window is "
                    + windowMinutes + " minutes.");
            }
        }
    }
    public boolean hasAttempts(Long examId) {
        return examAttemptRepository.existsByExamId(examId);
    }
    public void requireNoAttempts(Long examId, String action) {
        if (hasAttempts(examId)) {
            throw new IllegalArgumentException("Students have already attempted this exam, so it cannot be " + action + ".");
        }
    }
    public Exam createExam(Exam exam) {
        validateExam(exam);
        if (exam.getCourse() == null || exam.getCourse().getId() == null) {
            throw new IllegalArgumentException("Course id is required");
        }
        if (exam.getTeacher() == null || exam.getTeacher().getTeacherId() == null) {
            throw new IllegalArgumentException("Teacher id is required");
        }
        Course course = courseRepository.findById(exam.getCourse().getId())
                .orElseThrow(() -> new IllegalArgumentException("Course not found"));
        Teacher teacher = teacherRepository.findById(exam.getTeacher().getTeacherId())
                .orElseThrow(() -> new IllegalArgumentException("Teacher not found"));
        exam.setCourse(course);
        exam.setTeacher(teacher);
        if (exam.getStatus() == null) {
            exam.setStatus(Exam.ExamStatus.DRAFT);
        }
        return examRepository.save(exam);
    }

    public Exam updateExam(Long id, Exam updatedExam) {
        return examRepository.findById(id).map(exam -> {
            if (exam.getStatus() == Exam.ExamStatus.PUBLISHED) {
                throw new IllegalArgumentException("Exam is published. Unpublish it before editing.");
            }
            requireNoAttempts(id, "edited");
            validateExam(updatedExam);
            exam.setTitle(updatedExam.getTitle());
            exam.setSubject(updatedExam.getSubject());
            if (updatedExam.getCourse() != null
                    && updatedExam.getCourse().getId() != null) {
                courseRepository.findById(updatedExam.getCourse().getId())
                        .ifPresent(exam::setCourse);
            }
            if (updatedExam.getTeacher() != null
                    && updatedExam.getTeacher().getTeacherId() != null) {
                teacherRepository.findById(updatedExam.getTeacher().getTeacherId())
                        .ifPresent(exam::setTeacher);
            }
            exam.setDurationMinutes(updatedExam.getDurationMinutes());
            exam.setTotalMarks(updatedExam.getTotalMarks());
            exam.setPassMarks(updatedExam.getPassMarks());
            exam.setNegativeMarkingPerWrong(updatedExam.getNegativeMarkingPerWrong() == null
                ? BigDecimal.ZERO : updatedExam.getNegativeMarkingPerWrong());
            exam.setStartingTime(updatedExam.getStartingTime());
            exam.setEndTime(updatedExam.getEndTime());
            if (updatedExam.getStatus() != null) {
                exam.setStatus(updatedExam.getStatus());
            }
            return examRepository.save(exam);
        }).orElseThrow(() -> new IllegalArgumentException("Exam not found"));
    }

    public void deleteExam(Long id) {
        Exam exam = examRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Exam not found"));
        requireNoAttempts(id, "deleted");
        if (exam.getStatus() == Exam.ExamStatus.PUBLISHED) {
            throw new IllegalArgumentException("Exam is published. Unpublish it before deleting.");
        }
        examRepository.deleteById(id);
    }

    public void unpublishExam(Long id) {
        Exam exam = examRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Exam not found"));
        if (exam.getStatus() != Exam.ExamStatus.PUBLISHED) {
            throw new IllegalArgumentException("Exam is not published.");
        }
        requireNoAttempts(id, "unpublished");
        exam.setStatus(Exam.ExamStatus.DRAFT);
        examRepository.save(exam);
    }

    public void publishExam(Long id) {
        Exam exam = examRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Exam not found"));
        validateExam(exam);
        long count = countQuestions(id);
        if (count == 0) {
            throw new IllegalArgumentException("Add at least one question before publishing.");
        }
        BigDecimal sum = sumQuestionMarks(id);
        BigDecimal total = exam.getTotalMarks() != null ? exam.getTotalMarks() : BigDecimal.ZERO;
        if (sum.compareTo(total) != 0) {
            throw new IllegalArgumentException("Questions total " + fmt(sum) + " marks but the exam total is " + fmt(total) + " marks. Add or adjust questions, or change the exam total.");
        }
        exam.setStatus(Exam.ExamStatus.PUBLISHED);
        examRepository.save(exam);
    }

    private String fmt(BigDecimal v) {
        return v.stripTrailingZeros().toPlainString();
    }
}
