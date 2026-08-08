package com.autojobapply.matching;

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
import org.springframework.test.web.servlet.MvcResult;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class JobMatchingIT extends AbstractIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @BeforeEach
    void resetAi() {
        TestAiConfiguration.CHAT_MODE = "success";
    }

    @Test
    void matchesJobAgainstResumeWithDeterministicRecommendation() throws Exception {
        UUID userId = UUID.randomUUID();
        String auth = bearer(userId, "match-" + userId + "@example.com", "USER");

        MockMultipartFile file = new MockMultipartFile(
                "file",
                "cv.txt",
                "text/plain",
                """
                        SKILLS
                        Java, Spring Boot, PostgreSQL

                        EXPERIENCE
                        5 years building Java Spring Boot services.
                        """.getBytes(StandardCharsets.UTF_8)
        );
        String resumeId = objectMapper.readTree(mockMvc.perform(multipart("/api/v1/resumes/upload").file(file).header("Authorization", auth))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString()).get("id").asText();

        String jobId = objectMapper.readTree(mockMvc.perform(post("/api/v1/jobs")
                        .header("Authorization", auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title":"Backend Engineer",
                                  "company":"Acme",
                                  "description":"Need Java and Spring Boot with PostgreSQL",
                                  "skills":["Java","Spring Boot","PostgreSQL"],
                                  "experienceYears":3,
                                  "employmentType":"FULL_TIME",
                                  "sourceUrl":"https://example.com/jobs/1"
                                }
                                """))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString()).get("id").asText();

        mockMvc.perform(get("/api/v1/jobs")
                        .header("Authorization", auth)
                        .param("title", "Backend")
                        .param("sortBy", "title")
                        .param("sortDir", "asc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].id").value(jobId))
                .andExpect(jsonPath("$.totalElements").value(1));

        mockMvc.perform(post("/api/v1/matches")
                        .header("Authorization", auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"jobId":"%s","resumeId":"%s"}
                                """.formatted(jobId, resumeId)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.overallScore").exists())
                .andExpect(jsonPath("$.matchedSkills").isArray())
                .andExpect(jsonPath("$.recommendation").exists())
                .andExpect(jsonPath("$.skillScore").exists())
                .andExpect(jsonPath("$.semanticScore").exists());
    }
}
