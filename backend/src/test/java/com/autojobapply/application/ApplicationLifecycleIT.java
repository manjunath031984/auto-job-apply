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
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class ApplicationLifecycleIT extends AbstractIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void enforcesTransitionsIdempotencyAndExplicitSubmit() throws Exception {
        UUID userId = UUID.randomUUID();
        String auth = bearer(userId, "app-" + userId + "@example.com", "USER");
        String jobId = createJob(auth);

        MvcResult created = mockMvc.perform(post("/api/v1/applications")
                        .header("Authorization", auth)
                        .header("Idempotency-Key", "idem-" + jobId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"jobId\":\"" + jobId + "\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("SAVED"))
                .andReturn();
        String applicationId = objectMapper.readTree(created.getResponse().getContentAsString()).get("id").asText();

        mockMvc.perform(post("/api/v1/applications")
                        .header("Authorization", auth)
                        .header("Idempotency-Key", "idem-" + jobId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"jobId\":\"" + jobId + "\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(applicationId));

        mockMvc.perform(put("/api/v1/applications/" + applicationId + "/status")
                        .header("Authorization", auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"SUBMITTED\",\"confirmSubmit\":true}"))
                .andExpect(status().isBadRequest());

        mockMvc.perform(put("/api/v1/applications/" + applicationId + "/status")
                        .header("Authorization", auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"READY_TO_APPLY\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("READY_TO_APPLY"));

        mockMvc.perform(put("/api/v1/applications/" + applicationId + "/status")
                        .header("Authorization", auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"USER_REVIEW\"}"))
                .andExpect(status().isOk());

        mockMvc.perform(put("/api/v1/applications/" + applicationId + "/status")
                        .header("Authorization", auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"SUBMITTED\"}"))
                .andExpect(status().isBadRequest());

        mockMvc.perform(put("/api/v1/applications/" + applicationId + "/status")
                        .header("Authorization", auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"SUBMITTED\",\"confirmSubmit\":true,\"note\":\"approved by user\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SUBMITTED"))
                .andExpect(jsonPath("$.submittedAt").isNotEmpty());
    }

    @Test
    void concurrentCreatesYieldSingleActiveApplication() throws Exception {
        UUID userId = UUID.randomUUID();
        String auth = bearer(userId, "concurrent-" + userId + "@example.com", "USER");
        String jobId = createJob(auth);

        ExecutorService pool = Executors.newFixedThreadPool(4);
        Callable<String> task = () -> {
            MvcResult result = mockMvc.perform(post("/api/v1/applications")
                            .header("Authorization", auth)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"jobId\":\"" + jobId + "\"}"))
                    .andReturn();
            assertThat(result.getResponse().getStatus()).isIn(200, 201);
            return objectMapper.readTree(result.getResponse().getContentAsString()).get("id").asText();
        };
        Future<String> f1 = pool.submit(task);
        Future<String> f2 = pool.submit(task);
        Future<String> f3 = pool.submit(task);
        Future<String> f4 = pool.submit(task);
        String id1 = f1.get();
        String id2 = f2.get();
        String id3 = f3.get();
        String id4 = f4.get();
        pool.shutdownNow();
        assertThat(id1).isEqualTo(id2).isEqualTo(id3).isEqualTo(id4);
    }

    private String createJob(String auth) throws Exception {
        MvcResult jobResult = mockMvc.perform(post("/api/v1/jobs")
                        .header("Authorization", auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Platform Engineer\",\"company\":\"Example\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        JsonNode job = objectMapper.readTree(jobResult.getResponse().getContentAsString());
        return job.get("id").asText();
    }
}
