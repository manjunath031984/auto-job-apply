package com.autojobapply.ai.client;

import com.autojobapply.common.config.AppProperties;
import com.autojobapply.common.exception.ApiException;
import dev.langchain4j.data.embedding.Embedding;
import dev.langchain4j.data.segment.TextSegment;
import dev.langchain4j.model.embedding.EmbeddingModel;
import dev.langchain4j.model.openai.OpenAiEmbeddingModel;
import dev.langchain4j.model.output.Response;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

@Component
@ConditionalOnProperty(prefix = "app.openai", name = "enabled", havingValue = "true", matchIfMissing = true)
public class OpenAiEmbeddingClient implements EmbeddingClient {

    private final EmbeddingModel embeddingModel;

    public OpenAiEmbeddingClient(AppProperties appProperties) {
        AppProperties.OpenAi cfg = appProperties.getOpenAi();
        if (cfg.getApiKey() == null || cfg.getApiKey().isBlank()) {
            throw new IllegalStateException("OPENAI_API_KEY is required when app.openai.enabled=true");
        }
        this.embeddingModel = OpenAiEmbeddingModel.builder()
                .apiKey(cfg.getApiKey())
                .baseUrl(cfg.getBaseUrl())
                .modelName(cfg.getEmbeddingModel())
                .timeout(Duration.ofSeconds(cfg.getTimeoutSeconds()))
                .build();
    }

    @Override
    public List<float[]> embed(List<String> texts) {
        try {
            List<TextSegment> segments = texts.stream().map(TextSegment::from).toList();
            Response<List<Embedding>> response = embeddingModel.embedAll(segments);
            List<float[]> vectors = new ArrayList<>();
            for (Embedding embedding : response.content()) {
                vectors.add(toFloatArray(embedding.vector()));
            }
            return vectors;
        } catch (RuntimeException ex) {
            throw mapAiFailure(ex);
        }
    }

    private static float[] toFloatArray(float[] source) {
        float[] copy = new float[source.length];
        System.arraycopy(source, 0, copy, 0, source.length);
        return copy;
    }

    public static ApiException mapAiFailure(RuntimeException ex) {
        String message = ex.getMessage() == null ? "" : ex.getMessage().toLowerCase();
        if (message.contains("timeout") || message.contains("timed out")) {
            return new ApiException(HttpStatus.GATEWAY_TIMEOUT, "AI_TIMEOUT", "AI provider timed out");
        }
        if (message.contains("rate") || message.contains("429")) {
            return new ApiException(HttpStatus.TOO_MANY_REQUESTS, "AI_RATE_LIMITED", "AI provider rate limited");
        }
        return new ApiException(HttpStatus.BAD_GATEWAY, "AI_SERVICE_FAILURE", "AI provider request failed");
    }
}
