package com.autojobapply.discovery;

import com.autojobapply.support.AbstractIntegrationTest;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class JobDiscoveryIT extends AbstractIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void discoveryPipelineEndsInUserReviewWithoutAutoSubmit() throws Exception {
        UUID userId = UUID.randomUUID();
        String auth = bearer(userId, "discover-" + userId + "@example.com", "USER");

        mockMvc.perform(post("/api/v1/discovery/runs")
                        .header("Authorization", auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"query\":\"Java\",\"limit\":5}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("COMPLETED"))
                .andExpect(jsonPath("$.autoSubmitDisabled").value(true))
                .andExpect(jsonPath("$.rankedJobs").isArray())
                .andExpect(jsonPath("$.reviewRequiredMessage").exists());
    }
}
