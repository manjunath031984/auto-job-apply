package com.autojobapply.resume;

import com.autojobapply.support.AbstractIntegrationTest;
import com.autojobapply.support.TestAiConfiguration;
import com.fasterxml.jackson.databind.JsonNode;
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

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class ResumeUploadIT extends AbstractIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @BeforeEach
    void resetAi() {
        TestAiConfiguration.CHAT_MODE = "success";
    }

    @Test
    void uploadsTxtResumeAndCreatesChunks() throws Exception {
        UUID userId = UUID.randomUUID();
        String auth = bearer(userId, "upload-" + userId + "@example.com", "USER");
        String body = """
                SUMMARY
                Backend engineer with Java and Spring Boot.

                SKILLS
                Java, Spring Boot, PostgreSQL

                EXPERIENCE
                Built REST APIs with Java and Spring Boot for 4 years.
                """;
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "resume.txt",
                "text/plain",
                body.getBytes(StandardCharsets.UTF_8)
        );

        MvcResult uploaded = mockMvc.perform(multipart("/api/v1/resumes/upload")
                        .file(file)
                        .param("title", "Primary Resume")
                        .param("primary", "true")
                        .header("Authorization", auth))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PARSED"))
                .andReturn();
        String resumeId = objectMapper.readTree(uploaded.getResponse().getContentAsString()).get("id").asText();

        MvcResult versions = mockMvc.perform(get("/api/v1/resumes/" + resumeId + "/versions").header("Authorization", auth))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode versionArr = objectMapper.readTree(versions.getResponse().getContentAsString());
        assertThat(versionArr).isNotEmpty();
        String versionId = versionArr.get(0).get("id").asText();

        mockMvc.perform(get("/api/v1/resume-versions/" + versionId + "/sections").header("Authorization", auth))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].sectionType").exists());

        mockMvc.perform(get("/api/v1/resume-versions/" + versionId + "/chunks").header("Authorization", auth))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].content").exists());
    }

    @Test
    void rejectsOversizedAndInvalidUploads() throws Exception {
        UUID userId = UUID.randomUUID();
        String auth = bearer(userId, "badupload-" + userId + "@example.com", "USER");

        byte[] oversized = new byte[2 * 1024 * 1024];
        MockMultipartFile big = new MockMultipartFile("file", "big.txt", "text/plain", oversized);
        mockMvc.perform(multipart("/api/v1/resumes/upload").file(big).header("Authorization", auth))
                .andExpect(status().isBadRequest());

        MockMultipartFile exe = new MockMultipartFile("file", "malware.exe", "application/octet-stream", "xx".getBytes());
        mockMvc.perform(multipart("/api/v1/resumes/upload").file(exe).header("Authorization", auth))
                .andExpect(status().isBadRequest());

        MockMultipartFile traversal = new MockMultipartFile(
                "file",
                "../../evil.txt",
                "text/plain",
                "Skills\nJava".getBytes(StandardCharsets.UTF_8)
        );
        mockMvc.perform(multipart("/api/v1/resumes/upload").file(traversal).header("Authorization", auth))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.originalFilename").value("evil.txt"));
    }
}
