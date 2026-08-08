package com.autojobapply.rag.service;

import com.autojobapply.ai.client.ChatClient;
import com.autojobapply.ai.client.EmbeddingClient;
import com.autojobapply.ai.guardrail.PromptInjectionGuard;
import com.autojobapply.ai.prompt.PromptTemplate;
import com.autojobapply.ai.prompt.PromptTemplateService;
import com.autojobapply.common.config.AppProperties;
import com.autojobapply.common.exception.Exceptions;
import com.autojobapply.common.metrics.AppMetrics;
import com.autojobapply.common.security.SecurityUtils;
import com.autojobapply.rag.dto.RagDtos.RagQueryRequest;
import com.autojobapply.rag.dto.RagDtos.RagQueryResponse;
import com.autojobapply.rag.dto.RagDtos.SourceReference;
import com.autojobapply.resume.repository.ResumeRepository;
import com.autojobapply.resume.vector.ResumeEmbeddingRepository;
import com.autojobapply.resume.vector.ResumeEmbeddingRepository.SimilarChunk;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class RagQueryService {

    private final EmbeddingClient embeddingClient;
    private final ChatClient chatClient;
    private final ResumeEmbeddingRepository embeddingRepository;
    private final ResumeRepository resumeRepository;
    private final PromptTemplateService promptTemplateService;
    private final AppProperties appProperties;
    private final AppMetrics appMetrics;

    public RagQueryService(
            EmbeddingClient embeddingClient,
            ChatClient chatClient,
            ResumeEmbeddingRepository embeddingRepository,
            ResumeRepository resumeRepository,
            PromptTemplateService promptTemplateService,
            AppProperties appProperties,
            AppMetrics appMetrics
    ) {
        this.embeddingClient = embeddingClient;
        this.chatClient = chatClient;
        this.embeddingRepository = embeddingRepository;
        this.resumeRepository = resumeRepository;
        this.promptTemplateService = promptTemplateService;
        this.appProperties = appProperties;
        this.appMetrics = appMetrics;
    }

    @Transactional(readOnly = true)
    public RagQueryResponse query(RagQueryRequest request) {
        appMetrics.ragQuery();
        try {
            return appMetrics.timeRag(() -> doQuery(request));
        } catch (RuntimeException ex) {
            appMetrics.ragFailure();
            throw ex;
        }
    }

    private RagQueryResponse doQuery(RagQueryRequest request) {
        UUID userId = SecurityUtils.currentUserId();
        String question = PromptInjectionGuard.sanitizeUserQuestion(request.question());
        if (question.isBlank()) {
            throw Exceptions.badRequest("Question is required");
        }
        String warning = null;
        if (PromptInjectionGuard.looksLikeInjection(question)) {
            warning = "Potential prompt injection detected; treating question as untrusted input";
        }
        if (request.resumeId() != null) {
            resumeRepository.findByIdAndUserId(request.resumeId(), userId)
                    .orElseThrow(() -> Exceptions.notFound("Resume not found"));
        }

        int topK = request.topK() == null ? appProperties.getRag().getDefaultTopK() : request.topK();
        topK = Math.min(topK, appProperties.getRag().getMaxTopK());
        double threshold = request.similarityThreshold() == null
                ? appProperties.getRag().getDefaultSimilarityThreshold()
                : request.similarityThreshold();

        float[] queryEmbedding = embeddingClient.embedOne(question);
        List<SimilarChunk> chunks = embeddingRepository.similaritySearch(
                userId,
                queryEmbedding,
                topK,
                threshold,
                request.resumeId(),
                request.sectionType()
        );

        List<SourceReference> sources = chunks.stream()
                .map(c -> new SourceReference(
                        c.chunkId(),
                        c.resumeVersionId(),
                        c.chunkIndex(),
                        round(c.similarity()),
                        excerpt(c.content())
                ))
                .toList();

        if (sources.isEmpty()) {
            return new RagQueryResponse(
                    "The requested information is unavailable in your trusted resume context.",
                    true,
                    List.of(),
                    warning
            );
        }

        boolean includeAnswer = request.includeAnswer() == null || request.includeAnswer();
        if (!includeAnswer) {
            return new RagQueryResponse(null, false, sources, warning);
        }

        PromptTemplate template = promptTemplateService.requireActive("RAG_ANSWER");
        String context = chunks.stream()
                .map(c -> "[chunkId=" + c.chunkId() + " similarity=" + round(c.similarity()) + "]\n"
                        + PromptInjectionGuard.wrapUntrustedDocument(c.content()))
                .collect(Collectors.joining("\n\n"));
        String userPrompt = template.renderUserPrompt(Map.of(
                "question", question,
                "context", context
        ));
        String answer = chatClient.complete(template.getSystemPrompt(), userPrompt).trim();
        if (answer.isBlank()) {
            answer = "The requested information is unavailable in your trusted resume context.";
            return new RagQueryResponse(answer, true, sources, warning);
        }
        boolean unavailable = answer.toLowerCase().contains("unavailable")
                || answer.toLowerCase().contains("not found in")
                || answer.toLowerCase().contains("do not have");
        return new RagQueryResponse(answer, unavailable, sources, warning);
    }

    private static String excerpt(String content) {
        if (content == null) {
            return "";
        }
        return content.length() <= 280 ? content : content.substring(0, 280) + "...";
    }

    private static double round(double value) {
        return Math.round(value * 10000.0) / 10000.0;
    }
}
