package com.autojobapply.rag;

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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class VectorIsolationIT extends AbstractIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void userCannotRetrieveAnotherUsersResumeChunksViaRag() throws Exception {
        UUID userA = UUID.randomUUID();
        UUID userB = UUID.randomUUID();
        String authA = bearer(userA, "vec-a-" + userA + "@example.com", "USER");
        String authB = bearer(userB, "vec-b-" + userB + "@example.com", "USER");

        String resumeB = createResumeWithVersion(authB, "Secret B skills include Kubernetes and GraphQL");

        MvcResult ragA = mockMvc.perform(post("/api/v1/rag/query")
                        .header("Authorization", authA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"question":"What skills do I have?","resumeId":"%s","includeAnswer":false}
                                """.formatted(resumeB)))
                .andExpect(status().isNotFound())
                .andReturn();
        assertThat(ragA.getResponse().getContentAsString()).contains("NOT_FOUND");

        mockMvc.perform(get("/api/v1/resumes/" + resumeB).header("Authorization", authA))
                .andExpect(status().isForbidden());
    }

    private String createResumeWithVersion(String auth, String content) throws Exception {
        MvcResult resume = mockMvc.perform(post("/api/v1/resumes")
                        .header("Authorization", auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Owned Resume\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        String resumeId = objectMapper.readTree(resume.getResponse().getContentAsString()).get("id").asText();
        mockMvc.perform(post("/api/v1/resumes/" + resumeId + "/versions")
                        .header("Authorization", auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"contentText\":\"" + content + "\"}"))
                .andExpect(status().isCreated());
        return resumeId;
    }
}
