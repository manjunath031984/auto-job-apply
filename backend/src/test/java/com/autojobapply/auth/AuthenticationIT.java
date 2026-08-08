package com.autojobapply.auth;

import com.autojobapply.support.AbstractIntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.util.UUID;

import static org.hamcrest.Matchers.notNullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class AuthenticationIT extends AbstractIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void unauthenticatedRequestIsRejected() throws Exception {
        mockMvc.perform(get("/api/v1/auth/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }

    @Test
    void invalidJwtIsRejected() throws Exception {
        mockMvc.perform(get("/api/v1/auth/me").header("Authorization", "Bearer not-a-jwt"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void validJwtAuthenticatesAndProvisionsUser() throws Exception {
        UUID userId = UUID.randomUUID();
        mockMvc.perform(get("/api/v1/auth/me").header("Authorization", bearer(userId, "user@example.com", "USER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(userId.toString()))
                .andExpect(jsonPath("$.email").value("user@example.com"))
                .andExpect(jsonPath("$.role").value("USER"));
    }

    @Test
    void adminRoleIsRecognized() throws Exception {
        UUID adminId = UUID.randomUUID();
        mockMvc.perform(get("/api/v1/auth/me").header("Authorization", bearer(adminId, "admin@example.com", "ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("ADMIN"));
    }

    @Test
    void userCannotAccessAdminEndpoints() throws Exception {
        UUID userId = UUID.randomUUID();
        mockMvc.perform(get("/api/v1/admin/users").header("Authorization", bearer(userId, "user2@example.com", "USER")))
                .andExpect(status().isForbidden());
    }

    @Test
    void adminCanAccessAdminEndpoints() throws Exception {
        UUID adminId = UUID.randomUUID();
        mockMvc.perform(get("/api/v1/admin/users").header("Authorization", bearer(adminId, "admin2@example.com", "ADMIN")))
                .andExpect(status().isOk());
    }

    @Test
    void correlationIdIsReturned() throws Exception {
        mockMvc.perform(get("/actuator/health").header("X-Correlation-Id", "corr-test-1"))
                .andExpect(status().isOk())
                .andExpect(header().string("X-Correlation-Id", "corr-test-1"));
    }

    @Test
    void correlationIdIsGeneratedWhenMissing() throws Exception {
        mockMvc.perform(get("/actuator/health"))
                .andExpect(status().isOk())
                .andExpect(header().string("X-Correlation-Id", notNullValue()));
    }
}
