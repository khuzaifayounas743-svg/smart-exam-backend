package com.smartexam.backend.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.google.auth.oauth2.GoogleCredentials;
import com.smartexam.backend.entity.DeviceToken;
import com.smartexam.backend.repository.DeviceTokenRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.ByteArrayInputStream;
import java.io.FileInputStream;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

@Service
public class PushNotificationService {
    private static final Logger log = LoggerFactory.getLogger(PushNotificationService.class);
    private static final String FCM_SCOPE = "https://www.googleapis.com/auth/firebase.messaging";

    private final DeviceTokenRepository deviceTokens;
    private final ObjectMapper mapper = new ObjectMapper();
    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .build();

    @Value("${firebase.project.id:${FIREBASE_PROJECT_ID:}}")
    private String projectId;

    @Value("${firebase.service.account.json:${FIREBASE_SERVICE_ACCOUNT_JSON:}}")
    private String serviceAccountJson;

    @Value("${firebase.credentials.path:${FIREBASE_CREDENTIALS_PATH:}}")
    private String credentialsPath;

    private volatile GoogleCredentials credentials;
    private volatile boolean credentialsFailed;

    public PushNotificationService(DeviceTokenRepository deviceTokens) {
        this.deviceTokens = deviceTokens;
    }

    public boolean isConfigured() {
        return projectId != null && !projectId.isBlank()
                && ((serviceAccountJson != null && !serviceAccountJson.isBlank())
                || (credentialsPath != null && !credentialsPath.isBlank()));
    }

    private GoogleCredentials loadCredentials() {
        if (credentials != null) return credentials;
        if (credentialsFailed || !isConfigured()) return null;
        synchronized (this) {
            if (credentials != null) return credentials;
            if (credentialsFailed) return null;
            try {
                InputStream input;
                if (serviceAccountJson != null && !serviceAccountJson.isBlank()) {
                    input = new ByteArrayInputStream(serviceAccountJson.getBytes(StandardCharsets.UTF_8));
                } else {
                    input = new FileInputStream(credentialsPath);
                }
                try (input) {
                    credentials = GoogleCredentials.fromStream(input).createScoped(FCM_SCOPE);
                }
                return credentials;
            } catch (Exception e) {
                credentialsFailed = true;
                log.warn("Push notifications disabled: Firebase credentials could not be loaded: {}", e.getMessage());
                return null;
            }
        }
    }

    public void sendToUserAsync(Long userId, String title, String message, String type) {
        if (userId == null) return;
        CompletableFuture.runAsync(() -> {
            try {
                sendToUser(userId, title, message, type);
            } catch (Exception e) {
                log.warn("Push notification failed for user {}: {}", userId, e.getMessage());
            }
        });
    }

    @Transactional
    public void sendToUser(Long userId, String title, String message, String type) {
        if (!isConfigured()) {
            log.debug("Push notifications skipped: Firebase is not configured.");
            return;
        }
        GoogleCredentials creds = loadCredentials();
        if (creds == null) return;
        List<DeviceToken> tokens = deviceTokens.findByUser_Id(userId);
        if (tokens.isEmpty()) return;
        String accessToken;
        try {
            creds.refreshIfExpired();
            accessToken = creds.getAccessToken().getTokenValue();
        } catch (Exception e) {
            log.warn("Push notifications skipped: Firebase access token failed: {}", e.getMessage());
            return;
        }
        for (DeviceToken deviceToken : tokens) {
            sendToToken(accessToken, deviceToken, title, message, type);
        }
    }

    private void sendToToken(String accessToken, DeviceToken deviceToken, String title, String message, String type) {
        try {
            Map<String, Object> notification = new LinkedHashMap<>();
            notification.put("title", title == null ? "Smart Exam" : title);
            notification.put("body", message == null ? "" : message);
            Map<String, Object> data = new LinkedHashMap<>();
            data.put("type", type == null ? "" : type);
            data.put("title", title == null ? "" : title);
            data.put("message", message == null ? "" : message);
            Map<String, Object> msg = new LinkedHashMap<>();
            msg.put("token", deviceToken.getToken());
            msg.put("notification", notification);
            msg.put("data", data);
            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("message", msg);
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create("https://fcm.googleapis.com/v1/projects/" + projectId.trim() + "/messages:send"))
                    .timeout(Duration.ofSeconds(15))
                    .header("Authorization", "Bearer " + accessToken)
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(mapper.writeValueAsString(payload)))
                    .build();
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() >= 200 && response.statusCode() < 300) return;
            String body = response.body() == null ? "" : response.body();
            if (response.statusCode() == 404 || body.contains("UNREGISTERED") || body.contains("INVALID_ARGUMENT")) {
                deviceTokens.deleteByToken(deviceToken.getToken());
                log.info("Removed invalid device token for user {}", deviceToken.getUser() == null ? null : deviceToken.getUser().getId());
            } else {
                log.warn("FCM rejected push with status {}: {}", response.statusCode(), body);
            }
        } catch (Exception e) {
            log.warn("FCM push failed: {}", e.getMessage());
        }
    }
}
