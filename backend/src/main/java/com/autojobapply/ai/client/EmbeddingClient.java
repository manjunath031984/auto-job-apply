package com.autojobapply.ai.client;

import java.util.List;

public interface EmbeddingClient {
    List<float[]> embed(List<String> texts);

    default float[] embedOne(String text) {
        List<float[]> vectors = embed(List.of(text));
        if (vectors.isEmpty()) {
            throw new IllegalStateException("Embedding provider returned no vectors");
        }
        return vectors.getFirst();
    }
}
