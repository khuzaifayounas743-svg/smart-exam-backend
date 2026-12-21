package com.smartexam.backend.controller;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.smartexam.backend.entity.User;
import com.smartexam.backend.service.AccessService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.*;
@RestController
@RequestMapping("/api/ai/questions")
@CrossOrigin(origins = "*")
public class AiQuestionController {
    private final AccessService access;
    private final ObjectMapper mapper = new ObjectMapper();
    @Value("${groq.api.key:${GROQ_API_KEY:}}")
    private String apiKey;
    @Value("${groq.model:openai/gpt-oss-120b}")
    private String model;
    public AiQuestionController(AccessService access) {
        this.access = access;
    }
    private int count(Map<String, Object> body, String key) {
        Object value = body.get(key);
        if (value == null) return 0;
        try {
            return Math.max(0, Math.min(30, Integer.parseInt(value.toString())));
        } catch (Exception ex) {
            return 0;
        }
    }
    private double marksValue(Map<String, Object> body, String key, double fallback) {
        try {
            if (body.get(key) != null) {
                double value = Double.parseDouble(body.get(key).toString());
                if (value > 0 && value <= 1000) return value;
            }
        } catch (Exception ignored) {
        }
        return fallback;
    }
    private String text(JsonNode node, String field) {
        JsonNode value = node.get(field);
        return value == null || value.isNull() ? null : value.asText().trim();
    }
    private boolean blank(String value) {
        return value == null || value.isBlank();
    }
    private String normaliseCorrectOption(String raw, String type, Map<String, Object> question) {
        if (blank(raw)) return null;
        String value = raw.trim().toUpperCase();
        if (type.equals("TRUE_FALSE")) {
            if (value.equals("A") || value.startsWith("TRUE")) return "A";
            if (value.equals("B") || value.startsWith("FALSE")) return "B";
            return null;
        }
        if (value.matches("^[A-D]([\\).:\\s].*)?$")) return value.substring(0, 1);
        for (String letter : List.of("A", "B", "C", "D")) {
            Object option = question.get("option" + letter);
            if (option != null && option.toString().trim().equalsIgnoreCase(raw.trim())) return letter;
        }
        return null;
    }
    private Map<String, Object> validQuestion(JsonNode item, Map<String, Double> marksByType, Set<String> seen) {
        String type = text(item, "questionType");
        String questionText = text(item, "questionText");
        if (blank(type) || blank(questionText)) return null;
        type = type.toUpperCase();
        if (!marksByType.containsKey(type)) return null;
        String key = questionText.toLowerCase().replaceAll("[^a-z0-9]+", " ").trim();
        if (key.isEmpty() || seen.contains(key)) return null;
        Map<String, Object> question = new LinkedHashMap<>();
        question.put("questionText", questionText);
        question.put("questionType", type);
        if (type.equals("MCQ")) {
            Set<String> options = new HashSet<>();
            for (String letter : List.of("A", "B", "C", "D")) {
                String option = text(item, "option" + letter);
                if (blank(option) || !options.add(option.toLowerCase())) return null;
                question.put("option" + letter, option);
            }
            String correct = normaliseCorrectOption(text(item, "correctOption"), type, question);
            if (correct == null) return null;
            question.put("correctOption", correct);
            question.put("correctAnswer", null);
        } else if (type.equals("TRUE_FALSE")) {
            question.put("optionA", "True");
            question.put("optionB", "False");
            question.put("optionC", null);
            question.put("optionD", null);
            String correct = normaliseCorrectOption(text(item, "correctOption"), type, question);
            if (correct == null) return null;
            question.put("correctOption", correct);
            question.put("correctAnswer", null);
        } else {
            String answer = text(item, "correctAnswer");
            if (blank(answer)) return null;
            question.put("optionA", null);
            question.put("optionB", null);
            question.put("optionC", null);
            question.put("optionD", null);
            question.put("correctOption", null);
            question.put("correctAnswer", answer);
        }
        question.put("questionMarks", marksByType.get(type));
        seen.add(key);
        return question;
    }
    private List<Map<String, Object>> generateBatch(String topic, String difficulty, Map<String, Integer> wanted, Map<String, Double> marksByType, Set<String> seen) throws Exception {
        String prompt = "Create exam questions on the topic: " + topic + ". Difficulty: " + difficulty
            + ". Create exactly " + wanted.get("MCQ") + " MCQ, " + wanted.get("TRUE_FALSE") + " TRUE_FALSE, "
            + wanted.get("SHORT_ANSWER") + " SHORT_ANSWER and " + wanted.get("DESCRIPTIVE") + " DESCRIPTIVE questions. "
            + "Reply with only a valid JSON object in this shape: {\"questions\":[...]}. No markdown and no explanation. "
            + "Keep every question and model answer concise so the JSON is complete. "
            + "Each item must have questionText, questionType, optionA, optionB, optionC, optionD, correctOption, correctAnswer. "
            + "For MCQ, give four different options and correctOption as A, B, C or D, correctAnswer null. "
            + "For TRUE_FALSE, optionA True, optionB False, optionC null, optionD null, correctOption A for True or B for False, correctAnswer null. "
            + "For SHORT_ANSWER and DESCRIPTIVE, options and correctOption null, correctAnswer must be a clear model answer for teacher marking. "
            + "Questions must be correct, clear, different from each other and suitable for university students.";
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("model", model);
        payload.put("messages", List.of(
            Map.of("role", "system", "content", "You create accurate university exam questions and reply only with valid JSON."),
            Map.of("role", "user", "content", prompt)
        ));
        payload.put("temperature", 0.4);
        payload.put("max_completion_tokens", 8000);
        payload.put("response_format", Map.of("type", "json_object"));
        if (model != null && model.toLowerCase().contains("gpt-oss")) {
            payload.put("reasoning_effort", "low");
            payload.put("include_reasoning", false);
        }
        HttpRequest httpRequest = HttpRequest.newBuilder()
            .uri(URI.create("https://api.groq.com/openai/v1/chat/completions"))
            .timeout(Duration.ofSeconds(90))
            .header("Content-Type", "application/json")
            .header("Authorization", "Bearer " + apiKey.trim())
            .POST(HttpRequest.BodyPublishers.ofString(mapper.writeValueAsString(payload)))
            .build();
        HttpResponse<String> response = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(20))
            .build()
            .send(httpRequest, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() == 401 || response.statusCode() == 403) {
            throw new IllegalStateException("Groq API key was rejected. Check the key in application.properties and restart the backend.");
        }
        if (response.statusCode() == 429) {
            throw new IllegalStateException("Groq rate limit reached. Wait a minute and press Generate again.");
        }
        if (response.statusCode() == 400) {
            throw new IllegalStateException("Groq rejected the request. Check that groq.model in application.properties is a valid Groq model name.");
        }
        if (response.statusCode() != 200) {
            throw new IllegalStateException("Groq API failed with status " + response.statusCode() + ". Try again in a moment.");
        }
        JsonNode root = mapper.readTree(response.body());
        JsonNode choice = root.path("choices").path(0);
        if ("length".equals(choice.path("finish_reason").asText(""))) {
            throw new IllegalArgumentException("AI response was cut off");
        }
        String content = choice.path("message").path("content").asText("").trim();
        if (content.startsWith("```")) {
            content = content.replaceFirst("^```[a-zA-Z]*", "").replaceFirst("```$", "").trim();
        }
        JsonNode parsed = mapper.readTree(content);
        JsonNode array = parsed.isArray() ? parsed : parsed.path("questions");
        if (!array.isArray()) throw new IllegalArgumentException("AI did not return a question list");
        Map<String, Integer> accepted = new HashMap<>();
        List<Map<String, Object>> questions = new ArrayList<>();
        for (JsonNode item : array) {
            Map<String, Object> question = validQuestion(item, marksByType, seen);
            if (question == null) continue;
            String type = question.get("questionType").toString();
            if (accepted.getOrDefault(type, 0) >= wanted.getOrDefault(type, 0)) continue;
            accepted.put(type, accepted.getOrDefault(type, 0) + 1);
            questions.add(question);
        }
        return questions;
    }
    @PostMapping("/generate")
    public ResponseEntity<?> generate(HttpServletRequest request, @RequestBody Map<String, Object> body) {
        User user = access.current(request);
        access.requireRole(user, User.Role.TEACHER);
        if (apiKey == null || apiKey.isBlank()) {
            return ResponseEntity.status(503).body(Map.of("message", "Groq API key is not set on the backend. Set groq.api.key in application.properties and restart the backend."));
        }
        String topic = body.get("topic") == null ? "" : body.get("topic").toString().trim();
        if (topic.isEmpty()) return ResponseEntity.badRequest().body(Map.of("message", "Topic is required"));
        if (topic.length() > 300) topic = topic.substring(0, 300);
        Map<String, Integer> wanted = new LinkedHashMap<>();
        wanted.put("MCQ", count(body, "mcqCount"));
        wanted.put("TRUE_FALSE", count(body, "trueFalseCount"));
        wanted.put("SHORT_ANSWER", count(body, "shortAnswerCount"));
        wanted.put("DESCRIPTIVE", count(body, "descriptiveCount"));
        int total = wanted.values().stream().mapToInt(Integer::intValue).sum();
        if (total == 0 || total > 30) return ResponseEntity.badRequest().body(Map.of("message", "Choose between 1 and 30 questions in total"));
        String difficulty = body.get("difficulty") == null ? "Medium" : body.get("difficulty").toString().trim();
        Map<String, Double> marksByType = new HashMap<>();
        marksByType.put("MCQ", marksValue(body, "mcqMarks", 1));
        marksByType.put("TRUE_FALSE", marksValue(body, "trueFalseMarks", 1));
        marksByType.put("SHORT_ANSWER", marksValue(body, "shortAnswerMarks", 5));
        marksByType.put("DESCRIPTIVE", marksValue(body, "descriptiveMarks", 10));
        List<Map<String, Integer>> batches = new ArrayList<>();
        Map<String, Integer> remaining = new LinkedHashMap<>(wanted);
        while (remaining.values().stream().mapToInt(Integer::intValue).sum() > 0) {
            Map<String, Integer> batch = new LinkedHashMap<>();
            int room = 10;
            for (String type : wanted.keySet()) {
                int take = Math.min(room, remaining.get(type));
                batch.put(type, take);
                remaining.put(type, remaining.get(type) - take);
                room -= take;
            }
            batches.add(batch);
        }
        List<Map<String, Object>> questions = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        String lastError = null;
        for (Map<String, Integer> batch : batches) {
            for (int attempt = 0; attempt < 2; attempt++) {
                try {
                    questions.addAll(generateBatch(topic, difficulty, batch, marksByType, seen));
                    lastError = null;
                    break;
                } catch (IllegalStateException ex) {
                    return ResponseEntity.status(502).body(Map.of("message", ex.getMessage()));
                } catch (Exception ex) {
                    lastError = "AI response was incomplete. Please press Generate again, or generate fewer questions at one time.";
                }
            }
        }
        if (!questions.isEmpty()) {
            Map<String, Integer> missing = new LinkedHashMap<>();
            for (String type : wanted.keySet()) {
                long have = questions.stream().filter(q -> type.equals(q.get("questionType"))).count();
                missing.put(type, (int) Math.max(0, wanted.get(type) - have));
            }
            if (missing.values().stream().mapToInt(Integer::intValue).sum() > 0) {
                try {
                    questions.addAll(generateBatch(topic, difficulty, missing, marksByType, seen));
                } catch (Exception ignored) {
                }
            }
        }
        if (questions.isEmpty()) {
            return ResponseEntity.status(502).body(Map.of("message", lastError == null ? "Groq returned no usable questions. Try again with a clearer topic." : lastError));
        }
        return ResponseEntity.ok(questions);
    }
}
