package com.autojobapply.ai.client;

import com.autojobapply.common.config.AppProperties;
import com.autojobapply.common.exception.ApiException;
import dev.langchain4j.data.message.AiMessage;
import dev.langchain4j.data.message.SystemMessage;
import dev.langchain4j.data.message.UserMessage;
import dev.langchain4j.model.chat.ChatLanguageModel;
import dev.langchain4j.model.openai.OpenAiChatModel;
import dev.langchain4j.model.output.Response;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import java.time.Duration;

@Component
@ConditionalOnProperty(prefix = "app.openai", name = "enabled", havingValue = "true", matchIfMissing = true)
public class OpenAiChatClient implements ChatClient {

    private final ChatLanguageModel chatModel;

    public OpenAiChatClient(AppProperties appProperties) {
        AppProperties.OpenAi cfg = appProperties.getOpenAi();
        if (cfg.getApiKey() == null || cfg.getApiKey().isBlank()) {
            throw new IllegalStateException("OPENAI_API_KEY is required when app.openai.enabled=true");
        }
        this.chatModel = OpenAiChatModel.builder()
                .apiKey(cfg.getApiKey())
                .baseUrl(cfg.getBaseUrl())
                .modelName(cfg.getChatModel())
                .timeout(Duration.ofSeconds(cfg.getTimeoutSeconds()))
                .temperature(0.1)
                .build();
    }

    @Override
    public String complete(String systemPrompt, String userPrompt) {
        try {
            Response<AiMessage> response = chatModel.generate(
                    SystemMessage.from(systemPrompt),
                    UserMessage.from(userPrompt)
            );
            if (response == null || response.content() == null || response.content().text() == null) {
                throw new ApiException(HttpStatus.BAD_GATEWAY, "AI_MALFORMED_RESPONSE", "AI provider returned an empty response");
            }
            return response.content().text();
        } catch (ApiException ex) {
            throw ex;
        } catch (RuntimeException ex) {
            throw OpenAiEmbeddingClient.mapAiFailure(ex);
        }
    }
}
