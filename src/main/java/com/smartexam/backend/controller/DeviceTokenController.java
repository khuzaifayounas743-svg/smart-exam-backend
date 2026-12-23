package com.smartexam.backend.controller;
import com.smartexam.backend.entity.DeviceToken;
import com.smartexam.backend.entity.User;
import com.smartexam.backend.repository.DeviceTokenRepository;
import com.smartexam.backend.service.AccessService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;
@RestController
@Transactional
@RequestMapping("/api/device-tokens")
@CrossOrigin(origins = "*")
public class DeviceTokenController {
    private final DeviceTokenRepository deviceTokens;
    private final AccessService access;
    public DeviceTokenController(DeviceTokenRepository deviceTokens, AccessService access) {
        this.deviceTokens = deviceTokens;
        this.access = access;
    }
    @PostMapping
    public ResponseEntity<?> register(HttpServletRequest request, @RequestBody Map<String, Object> body) {
        User user = access.current(request);
        String token = body == null || body.get("token") == null ? "" : body.get("token").toString().trim();
        if (token.isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of("message", "Device token is required"));
        }
        String platform = body.get("platform") == null ? "" : body.get("platform").toString().trim();
        DeviceToken deviceToken = deviceTokens.findByToken(token).orElseGet(DeviceToken::new);
        deviceToken.setUser(user);
        deviceToken.setToken(token);
        deviceToken.setPlatform(platform.isEmpty() ? null : platform);
        deviceToken.setUpdatedAt(LocalDateTime.now());
        if (deviceToken.getCreatedAt() == null) deviceToken.setCreatedAt(LocalDateTime.now());
        deviceTokens.save(deviceToken);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("message", "Device token registered");
        out.put("platform", deviceToken.getPlatform());
        return ResponseEntity.ok(out);
    }
    @DeleteMapping
    public ResponseEntity<?> unregister(HttpServletRequest request, @RequestBody(required = false) Map<String, Object> body) {
        User user = access.current(request);
        String token = body == null || body.get("token") == null ? "" : body.get("token").toString().trim();
        if (!token.isEmpty()) {
            deviceTokens.findByToken(token).ifPresent(existing -> {
                if (existing.getUser() != null && user.getId().equals(existing.getUser().getId())) {
                    deviceTokens.deleteByToken(token);
                }
            });
        }
        return ResponseEntity.ok(Map.of("message", "Device token removed"));
    }
}
