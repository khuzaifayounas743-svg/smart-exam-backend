package com.smartexam.backend.service;
import com.smartexam.backend.dto.ExamSubmissionRequest;
import com.smartexam.backend.dto.ExamSubmissionResponse;
import com.smartexam.backend.dto.StudentExamQuestion;
import com.smartexam.backend.entity.*;
import com.smartexam.backend.repository.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;
@Service
public class ExamAttemptService {
    private final ExamRepository examRepository;
    private final QuestionRepository questionRepository;
    private final ExamAttemptRepository examAttemptRepository;
    private final QuestionAttemptRepository questionAttemptRepository;
    private final ResultRepository resultRepository;
    private final StudentRepository studentRepository;
    private final ExamAttemptStartRepository examAttemptStartRepository;
    public ExamAttemptService(ExamRepository examRepository, QuestionRepository questionRepository,
                              ExamAttemptRepository examAttemptRepository, QuestionAttemptRepository questionAttemptRepository,
                              ResultRepository resultRepository, StudentRepository studentRepository,
                              ExamAttemptStartRepository examAttemptStartRepository) {
        this.examRepository = examRepository;
        this.questionRepository = questionRepository;
        this.examAttemptRepository = examAttemptRepository;
        this.questionAttemptRepository = questionAttemptRepository;
        this.resultRepository = resultRepository;
        this.studentRepository = studentRepository;
        this.examAttemptStartRepository = examAttemptStartRepository;
    }
    @Transactional
    public List<StudentExamQuestion> getStudentQuestions(Long userId, Long examId) {
        Exam exam = examRepository.findById(examId).orElseThrow(() ->
            new ResponseStatusException(HttpStatus.NOT_FOUND, "Examination not found."));
        if (exam.getStatus() != Exam.ExamStatus.PUBLISHED) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "This examination is not published.");
        }
        Student student = studentRepository.findByUser_Id(userId).orElseThrow(() ->
            new ResponseStatusException(HttpStatus.NOT_FOUND, "Student not found."));
        if (examAttemptRepository.existsByExamIdAndRollNo(exam.getId(), student.getRollNo())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "You have already attempted this examination.");
        }
        requireWithinWindow(exam, true);
        ExamAttemptStart start = examAttemptStartRepository.findByExamIdAndRollNo(exam.getId(), student.getRollNo()).orElse(null);
        if (start == null) {
            start = new ExamAttemptStart();
            start.setExamId(exam.getId());
            start.setRollNo(student.getRollNo());
            start.setStartedAt(LocalDateTime.now());
            examAttemptStartRepository.saveAndFlush(start);
        } else {
            requireWithinTime(exam, start);
        }
        List<Question> questions = new ArrayList<>(questionRepository.findByExam_Id(examId));
        Collections.shuffle(questions);
        return questions.stream().map(q -> new StudentExamQuestion(
            q.getId(), q.getQuestionText(), q.getOptionA(), q.getOptionB(), q.getOptionC(), q.getOptionD(),
            q.getQuestionMarks(), q.getQuestionType() != null ? q.getQuestionType().name() : "MCQ")).collect(Collectors.toList());
    }
    @Transactional(readOnly = true)
    public List<Long> getAttemptedExamIds(Long userId) {
        Student student = studentRepository.findByUser_Id(userId).orElseThrow(() ->
            new ResponseStatusException(HttpStatus.NOT_FOUND, "Student not found."));
        return examAttemptRepository.findAttemptedExamIdsByRollNo(student.getRollNo());
    }
    @Transactional(readOnly = true)
    public List<Map<String, Object>> getHistory(Long userId) {
        Student student = studentRepository.findByUser_Id(userId).orElseThrow(() ->
            new ResponseStatusException(HttpStatus.NOT_FOUND, "Student not found."));
        List<Map<String, Object>> out = new ArrayList<>();
        for (ExamAttempt attempt : examAttemptRepository.findByRollNoOrderByAttemptEndDesc(student.getRollNo())) {
            Exam exam = examRepository.findById(attempt.getExamId()).orElse(null);
            Result result = resultRepository.findByAttemptId(attempt.getId()).orElse(null);
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("attemptId", attempt.getId());
            m.put("examId", attempt.getExamId());
            m.put("examTitle", exam != null ? exam.getTitle() : null);
            m.put("courseName", exam != null && exam.getCourse() != null ? exam.getCourse().getCourseName() : null);
            m.put("status", attempt.getStatus());
            m.put("submittedAt", attempt.getAttemptEnd() != null ? attempt.getAttemptEnd().toString() : null);
            boolean released = exam == null || exam.isResultsReleasedEffective();
            boolean pendingMarking = result != null && "PENDING".equals(result.getEvaluationStatus());
            boolean showMarks = released || pendingMarking;
            m.put("obtainedMarks", showMarks ? (result != null ? result.getMarksObtained() : attempt.getRawScore()) : null);
            m.put("totalMarks", exam != null ? exam.getTotalMarks() : null);
            m.put("percentage", showMarks && result != null ? result.getPercentage() : null);
            m.put("grade", showMarks && result != null ? result.getGrade() : null);
            m.put("resultStatus", showMarks ? (result != null ? result.getPassFailStatus() : null) : "NOT_RELEASED");
            m.put("evaluationStatus", showMarks ? (result != null ? result.getEvaluationStatus() : null) : "NOT_RELEASED");
            m.put("resultsReleased", released);
            out.add(m);
        }
        return out;
    }
    @Transactional
    public ExamSubmissionResponse submitExam(Long userId, ExamSubmissionRequest request) {
        if (request == null || request.getExamId() == null || request.getAnswers() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid examination submission.");
        }
        Student student = studentRepository.findByUser_Id(userId).orElseThrow(() ->
            new ResponseStatusException(HttpStatus.NOT_FOUND, "Student not found."));
        Exam exam = examRepository.findById(request.getExamId()).orElseThrow(() ->
            new ResponseStatusException(HttpStatus.NOT_FOUND, "Examination not found."));
        if (exam.getStatus() != Exam.ExamStatus.PUBLISHED) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "This examination is not published.");
        }
        if (examAttemptRepository.existsByExamIdAndRollNo(exam.getId(), student.getRollNo())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "You have already attempted this examination.");
        }
        ExamAttemptStart start = examAttemptStartRepository.findByExamIdAndRollNo(exam.getId(), student.getRollNo())
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST,
                "Examination session was not started. Open the examination again before submitting."));
        requireWithinWindow(exam, false);
        requireWithinTime(exam, start);
        List<Question> questions = questionRepository.findByExam_Id(exam.getId());
        if (questions.isEmpty()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "No questions available for this examination.");
        Set<Long> validIds = questions.stream().map(Question::getId).collect(Collectors.toSet());
        for (Long id : request.getAnswers().keySet()) {
            if (id == null || !validIds.contains(id)) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid question ID submitted.");
            }
        }
        BigDecimal questionTotal = BigDecimal.ZERO;
        for (Question q : questions) {
            if (q.getQuestionMarks() == null || q.getQuestionMarks().compareTo(BigDecimal.ZERO) <= 0) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid question marks.");
            }
            questionTotal = questionTotal.add(q.getQuestionMarks());
        }
        BigDecimal totalMarks = exam.getTotalMarks();
        if (totalMarks == null || questionTotal.compareTo(totalMarks) != 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Question marks do not match examination total marks.");
        }
        BigDecimal obtained = BigDecimal.ZERO;
        int pending = 0;
        List<QuestionAttempt> attempts = new ArrayList<>();
        for (Question q : questions) {
            String answer = request.getAnswers().get(q.getId());
            QuestionAttempt qa = new QuestionAttempt();
            qa.setQuestionId(q.getId());
            boolean written = q.getQuestionType() == Question.QuestionType.SHORT_ANSWER
                || q.getQuestionType() == Question.QuestionType.DESCRIPTIVE;
            if (written) {
                qa.setWrittenAnswer(answer == null ? null : answer.trim());
                qa.setIsCorrect(false);
                qa.setQuestionMarks(BigDecimal.ZERO);
                if (answer != null && !answer.isBlank()) {
                    qa.setMarkingStatus("PENDING");
                    pending++;
                } else {
                    qa.setMarkingStatus("MARKED");
                    qa.setAwardedMarks(BigDecimal.ZERO);
                }
            } else {
                if (answer != null && !answer.isBlank() && !answer.trim().matches("(?i)[ABCD]")) {
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Objective answers must be A, B, C or D.");
                }
                boolean correct = answer != null && q.getCorrectOption() != null
                    && answer.trim().equalsIgnoreCase(q.getCorrectOption().name());
                boolean attempted = answer != null && !answer.isBlank();
                BigDecimal negative = exam.getNegativeMarkingPerWrong() == null
                    ? BigDecimal.ZERO : exam.getNegativeMarkingPerWrong();
                BigDecimal awarded = correct ? q.getQuestionMarks()
                    : (attempted ? negative.negate() : BigDecimal.ZERO);
                obtained = obtained.add(awarded);
                qa.setSelectedOption(answer == null || answer.isBlank() ? null : answer.trim().toUpperCase());
                qa.setIsCorrect(correct);
                qa.setQuestionMarks(awarded);
                qa.setAwardedMarks(awarded);
                qa.setMarkingStatus("AUTO");
            }
            attempts.add(qa);
        }
        if (obtained.compareTo(BigDecimal.ZERO) < 0) obtained = BigDecimal.ZERO;
        BigDecimal percentage = obtained.multiply(new BigDecimal("100")).divide(totalMarks, 2, RoundingMode.HALF_UP);
        boolean evaluated = pending == 0;
        boolean passed = obtained.compareTo(exam.getPassMarks()) >= 0;
        ExamAttempt attempt = new ExamAttempt();
        attempt.setExamId(exam.getId());
        attempt.setRollNo(student.getRollNo());
        attempt.setRawScore(obtained);
        attempt.setAttemptEnd(LocalDateTime.now());
        attempt.setStatus(evaluated ? "EVALUATED" : "SUBMITTED");
        ExamAttempt saved = examAttemptRepository.saveAndFlush(attempt);
        for (QuestionAttempt qa : attempts) qa.setAttemptId(saved.getId());
        questionAttemptRepository.saveAll(attempts);
        Result result = new Result();
        result.setAttemptId(saved.getId());
        result.setUserId(userId);
        result.setMarksObtained(obtained);
        result.setPercentage(percentage);
        result.setGrade(evaluated ? calculateGrade(percentage, passed) : null);
        result.setPassFailStatus(evaluated ? (passed ? "PASS" : "FAIL") : "PENDING");
        result.setEvaluationStatus(evaluated ? "EVALUATED" : "PENDING");
        resultRepository.save(result);
        if (evaluated && !exam.isResultsReleasedEffective()) {
            return new ExamSubmissionResponse(saved.getId(), exam.getId(), null, totalMarks, null,
                saved.getStatus(), null, "NOT_RELEASED",
                "Examination submitted. Your result will be announced by your teacher.");
        }
        return new ExamSubmissionResponse(saved.getId(), exam.getId(), obtained, totalMarks, percentage,
            saved.getStatus(), result.getGrade(), result.getPassFailStatus(),
            evaluated ? "Examination submitted and result calculated successfully."
                      : "Examination submitted. Written answers are pending teacher marking.");
    }
private void requireWithinWindow(Exam exam, boolean starting) {
        LocalDateTime now = LocalDateTime.now();
        if (exam.getStartingTime() != null && now.isBefore(exam.getStartingTime())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                "This examination has not started yet. It starts at " + exam.getStartingTime() + ".");
        }
        if (exam.getEndTime() != null && now.isAfter(exam.getEndTime().plusMinutes(starting ? 0 : 2))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                "The examination window is closed. It ended at " + exam.getEndTime() + ".");
        }
    }
    private void requireWithinTime(Exam exam, ExamAttemptStart start) {
        int duration = exam.getDurationMinutes() != null && exam.getDurationMinutes() > 0 ? exam.getDurationMinutes() : 0;
        LocalDateTime deadline = start.getStartedAt().plusMinutes(duration + 2L);
        if (LocalDateTime.now().isAfter(deadline)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                "Examination time is over. Answers can no longer be submitted for this attempt.");
        }
    }
    public static String calculateGrade(BigDecimal percentage, boolean passed) {
        if (!passed) return "F";
        if (percentage.compareTo(new BigDecimal("90")) >= 0) return "A+";
        if (percentage.compareTo(new BigDecimal("85")) >= 0) return "A";
        if (percentage.compareTo(new BigDecimal("80")) >= 0) return "A-";
        if (percentage.compareTo(new BigDecimal("75")) >= 0) return "B+";
        if (percentage.compareTo(new BigDecimal("70")) >= 0) return "B";
        if (percentage.compareTo(new BigDecimal("65")) >= 0) return "B-";
        if (percentage.compareTo(new BigDecimal("60")) >= 0) return "C+";
        if (percentage.compareTo(new BigDecimal("55")) >= 0) return "C";
        return "D";
    }
}
