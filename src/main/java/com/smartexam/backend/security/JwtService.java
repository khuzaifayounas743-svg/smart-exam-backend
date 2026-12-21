package com.smartexam.backend.security;
import com.smartexam.backend.entity.User;
import org.springframework.stereotype.Service;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
@Service
public class JwtService {
    private final byte[] secret;
    public JwtService() {
        String configured = System.getenv("SMART_EXAM_JWT_SECRET");
        if (configured != null && configured.length() >= 32) {
            secret = configured.getBytes(StandardCharsets.UTF_8);
        } else {
            System.err.println("WARNING: SMART_EXAM_JWT_SECRET is not set or shorter than 32 characters. A temporary secret is being used, so every backend restart will log out all users. Set SMART_EXAM_JWT_SECRET in production.");
            secret = new byte[48];
            new SecureRandom().nextBytes(secret);
        }
    }
    public String create(User user) {
        long exp = Instant.now().getEpochSecond() + 8 * 60 * 60;
        String header = b64("{\"alg\":\"HS256\",\"typ\":\"JWT\"}");
        String payload = b64("{\"sub\":" + user.getId() + ",\"role\":\"" + user.getRole().name() + "\",\"tv\":" + (user.getTokenVersion() == null ? 0 : user.getTokenVersion()) + ",\"exp\":" + exp + "}");
        String data = header + "." + payload;
        return data + "." + sign(data);
    }
    public Claims verify(String token) {
        try {
            String[] parts = token.split("\\.");
            if (parts.length != 3) return null;
            String expected = sign(parts[0] + "." + parts[1]);
            if (!java.security.MessageDigest.isEqual(expected.getBytes(StandardCharsets.UTF_8), parts[2].getBytes(StandardCharsets.UTF_8))) return null;
            String json = new String(Base64.getUrlDecoder().decode(parts[1]), StandardCharsets.UTF_8);
            long exp = longValue(json, "exp");
            if (exp < Instant.now().getEpochSecond()) return null;
            return new Claims(longValue(json, "sub"), stringValue(json, "role"), (int) longValue(json, "tv"));
        } catch (Exception ex) {
            return null;
        }
    }
    private String sign(String data) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret, "HmacSHA256"));
            return Base64.getUrlEncoder().withoutPadding().encodeToString(mac.doFinal(data.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception ex) {
            throw new IllegalStateException("Token signing failed", ex);
        }
    }
    private String b64(String value) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(value.getBytes(StandardCharsets.UTF_8));
    }
    private long longValue(String json, String key) {
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("\"" + key + "\"\\s*:\\s*(\\d+)").matcher(json);
        if (!m.find()) throw new IllegalArgumentException(key);
        return Long.parseLong(m.group(1));
    }
    private String stringValue(String json, String key) {
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("\"" + key + "\"\\s*:\\s*\"([^\"]+)\"").matcher(json);
        if (!m.find()) throw new IllegalArgumentException(key);
        return m.group(1);
    }
    public record Claims(long userId, String role, int tokenVersion) {}
}
