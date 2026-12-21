package com.smartexam.backend.controller;
import com.smartexam.backend.entity.AppNotification;
import com.smartexam.backend.entity.User;
import com.smartexam.backend.repository.AppNotificationRepository;
import com.smartexam.backend.service.AccessService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
@RestController
@Transactional
@RequestMapping("/api/notifications")
@CrossOrigin(origins = "*")
public class NotificationController {
    private final AppNotificationRepository notifications;
    private final AccessService access;
    public NotificationController(AppNotificationRepository notifications, AccessService access) {
        this.notifications = notifications;
        this.access = access;
    }
    private Map<String, Object> toMap(AppNotification n) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", n.getId());
        m.put("title", n.getTitle());
        m.put("message", n.getMessage());
        m.put("type", n.getType());
        m.put("read", n.isRead());
        m.put("createdAt", n.getCreatedAt() != null ? n.getCreatedAt().toString() : null);
        return m;
    }
    @GetMapping
    public ResponseEntity<?> list(HttpServletRequest request) {
        User user = access.current(request);
        List<Map<String, Object>> out = notifications.findByUserIdOrderByCreatedAtDescIdDesc(user.getId())
            .stream().map(this::toMap).toList();
        return ResponseEntity.ok(out);
    }
    @PutMapping("/{id}/read")
    public ResponseEntity<?> markRead(HttpServletRequest request, @PathVariable Long id) {
        User user = access.current(request);
        AppNotification n = notifications.findByIdAndUserId(id, user.getId()).orElse(null);
        if (n == null) return ResponseEntity.status(404).body(Map.of("message", "Notification not found"));
        n.setRead(true);
        notifications.save(n);
        return ResponseEntity.ok(toMap(n));
    }
    @PutMapping("/read-all")
    public ResponseEntity<?> markAllRead(HttpServletRequest request) {
        User user = access.current(request);
        List<AppNotification> mine = notifications.findByUserIdOrderByCreatedAtDescIdDesc(user.getId());
        for (AppNotification n : mine) n.setRead(true);
        notifications.saveAll(mine);
        return ResponseEntity.ok(Map.of("message", "All notifications marked as read"));
    }
}
