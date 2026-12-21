package com.smartexam.backend.service;
import com.smartexam.backend.entity.*;
import com.smartexam.backend.repository.*;
import org.springframework.stereotype.Service;
import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.Set;
@Service
public class NotificationService {
    private final AppNotificationRepository notifications;
    private final EnrollmentRepository enrollments;
    private final StudentRepository students;
    private final ExamAttemptRepository attempts;
    public NotificationService(AppNotificationRepository notifications, EnrollmentRepository enrollments,
                               StudentRepository students, ExamAttemptRepository attempts) {
        this.notifications = notifications;
        this.enrollments = enrollments;
        this.students = students;
        this.attempts = attempts;
    }
    public void notifyUser(Long userId, String title, String message, String type) {
        if (userId == null) return;
        AppNotification n = new AppNotification();
        n.setUserId(userId);
        n.setTitle(title);
        n.setMessage(message);
        n.setType(type);
        n.setRead(false);
        n.setCreatedAt(LocalDateTime.now());
        notifications.save(n);
    }
    public void notifyOfferingStudents(Long offeringId, String title, String message, String type) {
        if (offeringId == null) return;
        Set<Long> sent = new HashSet<>();
        for (Enrollment e : enrollments.findByOffering_IdAndStatus(offeringId, "ENROLLED")) {
            students.findById(e.getRollNo()).ifPresent(s -> {
                if (s.getUser() != null && sent.add(s.getUser().getId())) {
                    notifyUser(s.getUser().getId(), title, message, type);
                }
            });
        }
    }
    public void notifyAttemptedStudents(Long examId, String title, String message, String type) {
        Set<Long> sent = new HashSet<>();
        for (ExamAttempt a : attempts.findByExamId(examId)) {
            students.findById(a.getRollNo()).ifPresent(s -> {
                if (s.getUser() != null && sent.add(s.getUser().getId())) {
                    notifyUser(s.getUser().getId(), title, message, type);
                }
            });
        }
    }
}
