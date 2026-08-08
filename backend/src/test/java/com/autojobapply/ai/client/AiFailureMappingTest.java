package com.autojobapply.ai.client;

import com.autojobapply.common.exception.ApiException;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import static org.assertj.core.api.Assertions.assertThat;

class AiFailureMappingTest {

    @Test
    void mapsTimeoutRateLimitAndGenericFailures() {
        ApiException timeout = OpenAiEmbeddingClient.mapAiFailure(new RuntimeException("request timed out"));
        assertThat(timeout.getStatus()).isEqualTo(HttpStatus.GATEWAY_TIMEOUT);
        assertThat(timeout.getCode()).isEqualTo("AI_TIMEOUT");

        ApiException rate = OpenAiEmbeddingClient.mapAiFailure(new RuntimeException("HTTP 429 rate limit"));
        assertThat(rate.getStatus()).isEqualTo(HttpStatus.TOO_MANY_REQUESTS);

        ApiException generic = OpenAiEmbeddingClient.mapAiFailure(new RuntimeException("boom"));
        assertThat(generic.getStatus()).isEqualTo(HttpStatus.BAD_GATEWAY);
        assertThat(generic.getCode()).isEqualTo("AI_SERVICE_FAILURE");
    }
}
