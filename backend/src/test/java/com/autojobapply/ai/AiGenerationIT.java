package com.autojobapply.ai;

import com.autojobapply.support.AbstractIntegrationTest;
import com.autojobapply.support.TestAiConfiguration;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class AiGenerationIT extends AbstractIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    private String auth;
    private String resumeId;
    private String jobId;

    @BeforeEach
    void setUp() throws Exception {
        TestAiConfiguration.CHAT_MODE = "success";
        UUID userId = UUID.randomUUID();
        auth = bearer(userId, "ai-" + userId + "@example.com", "USER");
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "cv.txt",
                "text/plain",
                """
                        SKILLS
                        Java, Spring Boot

                        EXPERIENCE
                        Built APIs with Java and Spring Boot.
                        """.getBytes(StandardCharsets.UTF_8)
        );
        resumeId = objectMapper.readTree(mockMvc.perform(multipart("/api/v1/resumes/upload").file(file).header("Authorization", auth))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString()).get("id").asText();
        jobId = objectMapper.readTree(mockMvc.perform(post("/api/v1/jobs")
                        .header("Authorization", auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":"Java Engineer","company":"Acme","description":"Java Spring Boot","skills":["Java","Spring Boot"]}
                                """))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString()).get("id").asText();
    }

    @Test
    void generatesCustomResumeAndCoverLetterFromFacts() throws Exception {
        mockMvc.perform(post("/api/v1/ai/resumes/customize")
                        .header("Authorization", auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"jobId":"%s","resumeId":"%s"}
                                """.formatted(jobId, resumeId)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.content").value(org.hamcrest.Matchers.containsString("Java")));

        mockMvc.perform(post("/api/v1/ai/cover-letters/generate")
                        .header("Authorization", auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"jobId":"%s","resumeId":"%s"}
                                """.formatted(jobId, resumeId)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.content").isNotEmpty());
    }

    @Test
    void handlesMalformedTimeoutAndRateLimitFailures() throws Exception {
        TestAiConfiguration.CHAT_MODE = "malformed";
        mockMvc.perform(post("/api/v1/ai/resumes/customize")
                        .header("Authorization", auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"jobId":"%s","resumeId":"%s"}
                                """.formatted(jobId, resumeId)))
                .andExpect(status().isBadGateway())
                .andExpect(jsonPath("$.code").value("AI_MALFORMED_RESPONSE"));

        TestAiConfiguration.CHAT_MODE = "timeout";
        mockMvc.perform(post("/api/v1/ai/cover-letters/generate")
                        .header("Authorization", auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"jobId":"%s","resumeId":"%s"}
                                """.formatted(jobId, resumeId)))
                .andExpect(status().isGatewayTimeout())
                .andExpect(jsonPath("$.code").value("AI_TIMEOUT"));

        TestAiConfiguration.CHAT_MODE = "rate_limit";
        mockMvc.perform(post("/api/v1/ai/cover-letters/generate")
                        .header("Authorization", auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"jobId":"%s","resumeId":"%s"}
                                """.formatted(jobId, resumeId)))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.code").value("AI_RATE_LIMITED"));

        TestAiConfiguration.CHAT_MODE = "service_failure";
        mockMvc.perform(post("/api/v1/ai/cover-letters/generate")
                        .header("Authorization", auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"jobId":"%s","resumeId":"%s"}
                                """.formatted(jobId, resumeId)))
                .andExpect(status().isBadGateway())
                .andExpect(jsonPath("$.code").value("AI_SERVICE_FAILURE"));
    }
}
