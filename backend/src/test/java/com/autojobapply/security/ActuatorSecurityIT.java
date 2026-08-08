package com.autojobapply.security;

import com.autojobapply.support.AbstractIntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class ActuatorSecurityIT extends AbstractIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void healthProbesArePublicButMetricsRequireAdmin() throws Exception {
        mockMvc.perform(get("/actuator/health")).andExpect(status().isOk());
        mockMvc.perform(get("/actuator/health/liveness")).andExpect(status().isOk());
        mockMvc.perform(get("/actuator/health/readiness")).andExpect(status().isOk());

        mockMvc.perform(get("/actuator/metrics")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/actuator/prometheus")).andExpect(status().isUnauthorized());

        String userAuth = bearer(UUID.randomUUID(), "user-act@" + UUID.randomUUID() + ".com", "USER");
        mockMvc.perform(get("/actuator/metrics").header("Authorization", userAuth))
                .andExpect(status().isForbidden());

        String adminAuth = bearer(UUID.randomUUID(), "admin-act@" + UUID.randomUUID() + ".com", "ADMIN");
        mockMvc.perform(get("/actuator/metrics").header("Authorization", adminAuth))
                .andExpect(status().isOk());
        mockMvc.perform(get("/actuator/info").header("Authorization", adminAuth))
                .andExpect(status().isOk());
    }
}
