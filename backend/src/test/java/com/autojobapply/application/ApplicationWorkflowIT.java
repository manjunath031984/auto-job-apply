package com.autojobapply.application;

import com.autojobapply.support.AbstractIntegrationTest;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class ApplicationWorkflowIT extends AbstractIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void createSavedAndExplicitlyMarkSubmitted() throws Exception {
        UUID userId = UUID.randomUUID();
        String auth = bearer(userId, "workflow-" + userId + "@example.com", "USER");

        MvcResult jobResult = mockMvc.perform(post("/api/v1/jobs")
                        .header("Authorization", auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Platform Engineer\",\"company\":\"Example\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        String jobId = objectMapper.readTree(jobResult.getResponse().getContentAsString()).get("id").asText();

        MvcResult appResult = mockMvc.perform(post("/api/v1/applications")
                        .header("Authorization", auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"jobId\":\"" + jobId + "\",\"notes\":\"prep\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("SAVED"))
                .andReturn();
        JsonNode app = objectMapper.readTree(appResult.getResponse().getContentAsString());
        assertThat(app.get("submittedAt").isNull()).isTrue();
        String applicationId = app.get("id").asText();

        mockMvc.perform(put("/api/v1/applications/" + applicationId + "/status")
                        .header("Authorization", auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"READY_TO_APPLY\"}"))
                .andExpect(status().isOk());
        mockMvc.perform(put("/api/v1/applications/" + applicationId + "/status")
                        .header("Authorization", auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"USER_REVIEW\"}"))
                .andExpect(status().isOk());
        mockMvc.perform(put("/api/v1/applications/" + applicationId + "/status")
                        .header("Authorization", auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"SUBMITTED\",\"confirmSubmit\":true,\"note\":\"user approved submit\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SUBMITTED"))
                .andExpect(jsonPath("$.submittedAt").isNotEmpty());
    }

    @Test
    void invalidStatusIsRejected() throws Exception {
        UUID userId = UUID.randomUUID();
        String auth = bearer(userId, "badstatus-" + userId + "@example.com", "USER");
        MvcResult jobResult = mockMvc.perform(post("/api/v1/jobs")
                        .header("Authorization", auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"QA Engineer\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        String jobId = objectMapper.readTree(jobResult.getResponse().getContentAsString()).get("id").asText();
        MvcResult appResult = mockMvc.perform(post("/api/v1/applications")
                        .header("Authorization", auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"jobId\":\"" + jobId + "\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        String applicationId = objectMapper.readTree(appResult.getResponse().getContentAsString()).get("id").asText();

        mockMvc.perform(put("/api/v1/applications/" + applicationId + "/status")
                        .header("Authorization", auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"AUTO_HACKED\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("BAD_REQUEST"));
    }
}
