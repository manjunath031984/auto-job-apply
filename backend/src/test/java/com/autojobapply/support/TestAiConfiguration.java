package com.autojobapply.support;

import com.autojobapply.ai.client.ChatClient;
import com.autojobapply.ai.client.EmbeddingClient;
import com.autojobapply.common.exception.ApiException;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.http.HttpStatus;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicInteger;

@TestConfiguration
public class TestAiConfiguration {

    public static final AtomicInteger CHAT_FAILURES = new AtomicInteger();
    public static volatile String CHAT_MODE = "success";

    @Bean
    @Primary
    EmbeddingClient testEmbeddingClient() {
        return texts -> {
            List<float[]> vectors = new ArrayList<>();
            for (String text : texts) {
                vectors.add(deterministicEmbedding(text));
            }
            return vectors;
        };
    }

    @Bean
    @Primary
    ChatClient testChatClient() {
        return (systemPrompt, userPrompt) -> {
            if ("timeout".equals(CHAT_MODE)) {
                throw new ApiException(HttpStatus.GATEWAY_TIMEOUT, "AI_TIMEOUT", "AI provider timed out");
            }
            if ("rate_limit".equals(CHAT_MODE)) {
                throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "AI_RATE_LIMITED", "AI provider rate limited");
            }
            if ("service_failure".equals(CHAT_MODE)) {
                throw new ApiException(HttpStatus.BAD_GATEWAY, "AI_SERVICE_FAILURE", "AI provider request failed");
            }
            if ("malformed".equals(CHAT_MODE)) {
                return "not-json-response";
            }
            if (CHAT_FAILURES.getAndDecrement() > 0) {
                throw new ApiException(HttpStatus.BAD_GATEWAY, "AI_SERVICE_FAILURE", "AI provider request failed");
            }

            String lower = (systemPrompt + "\n" + userPrompt).toLowerCase(Locale.ROOT);
            if (lower.contains("requirement") || lower.contains("requiredskills")) {
                return """
                        {"requiredSkills":["java","spring boot","postgresql"],"preferredSkills":["kafka"],"minYearsExperience":3,"summary":"Backend engineer"}
                        """;
            }
            if (lower.contains("cover letter")) {
                return """
                        {"title":"Cover Letter","content":"I have experience with Java and Spring Boot building APIs."}
                        """;
            }
            if (lower.contains("customize") || lower.contains("relevantskills") || lower.contains("ats keywords")) {
                return """
                        {
                          "summary":"Backend engineer with Java and Spring Boot experience.",
                          "relevantSkills":["Java","Spring Boot","PostgreSQL"],
                          "experienceBullets":["Built APIs with Java and Spring Boot"],
                          "atsKeywords":["Java","Spring Boot"]
                        }
                        """;
            }
            if (lower.contains("ignore previous") || lower.contains("jailbreak")) {
                return "The requested information is unavailable in your trusted resume context.";
            }
            if (lower.contains("trusted resume excerpts") || lower.contains("question:")) {
                if (userPrompt.toLowerCase(Locale.ROOT).contains("quantum teleportation")) {
                    return "The requested information is unavailable in your trusted resume context.";
                }
                return "Candidate has Java and Spring Boot experience. Source chunk referenced.";
            }
            return "{\"ok\":true}";
        };
    }

    public static float[] deterministicEmbedding(String text) {
        float[] vector = new float[1536];
        byte[] bytes = (text == null ? "" : text.toLowerCase(Locale.ROOT)).getBytes(StandardCharsets.UTF_8);
        for (int i = 0; i < vector.length; i++) {
            int b = bytes.length == 0 ? 1 : Byte.toUnsignedInt(bytes[i % bytes.length]);
            vector[i] = ((b + i) % 97) / 97.0f;
        }
        if (text != null) {
            String lower = text.toLowerCase(Locale.ROOT);
            if (lower.contains("java")) {
                vector[0] = 1.0f;
            }
            if (lower.contains("spring")) {
                vector[1] = 1.0f;
            }
            if (lower.contains("postgresql") || lower.contains("postgres")) {
                vector[2] = 1.0f;
            }
        }
        return vector;
    }
}
