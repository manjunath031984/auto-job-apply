package com.autojobapply.ai.client;

public interface ChatClient {
    String complete(String systemPrompt, String userPrompt);
}
