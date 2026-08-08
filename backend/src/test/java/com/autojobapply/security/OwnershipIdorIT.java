package com.autojobapply.security;

import com.autojobapply.support.AbstractIntegrationTest;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class OwnershipIdorIT extends AbstractIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    private UUID userA;
    private UUID userB;
    private String authA;
    private String authB;

    @BeforeEach
    void setUpUsers() {
        userA = UUID.randomUUID();
        userB = UUID.randomUUID();
        authA = bearer(userA, "usera-" + userA + "@example.com", "USER");
        authB = bearer(userB, "userb-" + userB + "@example.com", "USER");
    }

    @Test
    void userACannotAccessUserBProfile() throws Exception {
        MvcResult profileB = mockMvc.perform(get("/api/v1/profiles/me").header("Authorization", authB))
                .andExpect(status().isOk())
                .andReturn();
        String profileBId = objectMapper.readTree(profileB.getResponse().getContentAsString()).get("id").asText();

        mockMvc.perform(get("/api/v1/profiles/" + profileBId).header("Authorization", authA))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
    }

    @Test
    void userACannotAccessUserBResumeVersionOrChunk() throws Exception {
        String resumeId = createResume(authB, "B Resume");
        String versionId = createVersion(authB, resumeId, "content owned by B");
        String chunkId = createChunk(authB, versionId, 0, "chunk owned by B");

        mockMvc.perform(get("/api/v1/resumes/" + resumeId).header("Authorization", authA))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/resume-versions/" + versionId).header("Authorization", authA))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/resume-chunks/" + chunkId).header("Authorization", authA))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/resumes/" + resumeId + "/versions").header("Authorization", authA))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/resume-versions/" + versionId + "/chunks").header("Authorization", authA))
                .andExpect(status().isForbidden());
    }

    @Test
    void userACannotAccessUserBOwnedJob() throws Exception {
        String jobId = createJob(authB, "Secret Role at B Corp");
        mockMvc.perform(get("/api/v1/jobs/" + jobId).header("Authorization", authA))
                .andExpect(status().isForbidden());
    }

    @Test
    void userACannotAccessUserBApplicationOrGeneratedDocuments() throws Exception {
        String jobId = createJob(authB, "Backend Engineer");
        String applicationId = createApplication(authB, jobId);
        String generatedId = createGeneratedResume(authB, "Tailored CV", "Generated for B only");
        String coverId = createCoverLetter(authB, "Cover", "Cover for B only");

        mockMvc.perform(get("/api/v1/applications/" + applicationId).header("Authorization", authA))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/generated-resumes/" + generatedId).header("Authorization", authA))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/cover-letters/" + coverId).header("Authorization", authA))
                .andExpect(status().isForbidden());
    }

    @Test
    void ownerCanAccessOwnResources() throws Exception {
        String resumeId = createResume(authA, "A Resume");
        mockMvc.perform(get("/api/v1/resumes/" + resumeId).header("Authorization", authA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.userId").value(userA.toString()));
    }

    @Test
    void adminCanAccessOtherUserProfile() throws Exception {
        MvcResult profileB = mockMvc.perform(get("/api/v1/profiles/me").header("Authorization", authB))
                .andExpect(status().isOk())
                .andReturn();
        String profileBId = objectMapper.readTree(profileB.getResponse().getContentAsString()).get("id").asText();

        String adminAuth = bearer(UUID.randomUUID(), "admin-idor-" + UUID.randomUUID() + "@example.com", "ADMIN");
        mockMvc.perform(get("/api/v1/profiles/" + profileBId).header("Authorization", adminAuth))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(profileBId));
    }

    @Test
    void updatingOwnProfileWorks() throws Exception {
        mockMvc.perform(put("/api/v1/profiles/me")
                        .header("Authorization", authA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"fullName":"User A","headline":"Engineer"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fullName").value("User A"))
                .andExpect(jsonPath("$.userId").value(userA.toString()));
    }

    private String createResume(String auth, String title) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/resumes")
                        .header("Authorization", auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"" + title + "\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("id").asText();
    }

    private String createVersion(String auth, String resumeId, String content) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/resumes/" + resumeId + "/versions")
                        .header("Authorization", auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"contentText\":\"" + content + "\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("id").asText();
    }

    private String createChunk(String auth, String versionId, int index, String content) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/resume-versions/" + versionId + "/chunks")
                        .header("Authorization", auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"chunkIndex\":" + index + ",\"content\":\"" + content + "\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("id").asText();
    }

    private String createJob(String auth, String title) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/jobs")
                        .header("Authorization", auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"" + title + "\",\"company\":\"Acme\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("id").asText();
    }

    private String createApplication(String auth, String jobId) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/applications")
                        .header("Authorization", auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"jobId\":\"" + jobId + "\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        JsonNode body = objectMapper.readTree(result.getResponse().getContentAsString());
        assertThat(body.get("status").asText()).isEqualTo("SAVED");
        return body.get("id").asText();
    }

    private String createGeneratedResume(String auth, String title, String content) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/generated-resumes")
                        .header("Authorization", auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"" + title + "\",\"content\":\"" + content + "\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("id").asText();
    }

    private String createCoverLetter(String auth, String title, String content) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/cover-letters")
                        .header("Authorization", auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"" + title + "\",\"content\":\"" + content + "\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("id").asText();
    }
}
