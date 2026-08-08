package com.autojobapply.common.metrics;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import org.springframework.stereotype.Component;

import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

@Component
public class AppMetrics {

    private final MeterRegistry registry;
    private final Counter ragQueries;
    private final Counter ragFailures;
    private final Counter aiFailures;
    private final Counter aiSuccess;
    private final Counter applicationCreated;
    private final Counter applicationSubmitted;
    private final Counter applicationTransitionRejected;
    private final Counter cacheHits;
    private final Counter cacheMisses;
    private final Counter cacheFallbacks;
    private final Counter redisFailures;
    private final Timer apiLatency;
    private final Timer ragLatency;
    private final Timer aiLatency;

    public AppMetrics(MeterRegistry registry) {
        this.registry = registry;
        this.ragQueries = Counter.builder("aja.rag.queries").description("RAG queries executed").register(registry);
        this.ragFailures = Counter.builder("aja.rag.failures").description("RAG query failures").register(registry);
        this.aiFailures = Counter.builder("aja.ai.failures").description("AI provider failures").register(registry);
        this.aiSuccess = Counter.builder("aja.ai.success").description("AI provider successes").register(registry);
        this.applicationCreated = Counter.builder("aja.application.created").description("Applications created").register(registry);
        this.applicationSubmitted = Counter.builder("aja.application.submitted").description("Applications submitted").register(registry);
        this.applicationTransitionRejected = Counter.builder("aja.application.transition.rejected")
                .description("Invalid application status transitions").register(registry);
        this.cacheHits = Counter.builder("aja.cache.hits").description("Cache hits").register(registry);
        this.cacheMisses = Counter.builder("aja.cache.misses").description("Cache misses").register(registry);
        this.cacheFallbacks = Counter.builder("aja.cache.fallbacks").description("Local cache fallbacks").register(registry);
        this.redisFailures = Counter.builder("aja.redis.failures").description("Redis operation failures").register(registry);
        this.apiLatency = Timer.builder("aja.api.latency").description("API handler latency").register(registry);
        this.ragLatency = Timer.builder("aja.rag.latency").description("RAG query latency").register(registry);
        this.aiLatency = Timer.builder("aja.ai.latency").description("AI call latency").register(registry);
    }

    public void ragQuery() {
        ragQueries.increment();
    }

    public void ragFailure() {
        ragFailures.increment();
    }

    public void aiFailure() {
        aiFailures.increment();
    }

    public void aiSuccess() {
        aiSuccess.increment();
    }

    public void applicationCreated() {
        applicationCreated.increment();
    }

    public void applicationSubmitted() {
        applicationSubmitted.increment();
    }

    public void applicationTransitionRejected() {
        applicationTransitionRejected.increment();
    }

    public void cacheHit() {
        cacheHits.increment();
    }

    public void cacheMiss() {
        cacheMisses.increment();
    }

    public void cacheFallback() {
        cacheFallbacks.increment();
    }

    public void redisFailure() {
        redisFailures.increment();
    }

    public <T> T timeApi(Supplier<T> supplier) {
        return time(apiLatency, supplier);
    }

    public <T> T timeRag(Supplier<T> supplier) {
        return time(ragLatency, supplier);
    }

    public <T> T timeAi(Supplier<T> supplier) {
        return time(aiLatency, supplier);
    }

    public void recordApiMillis(long millis) {
        apiLatency.record(millis, TimeUnit.MILLISECONDS);
    }

    public MeterRegistry registry() {
        return registry;
    }

    private static <T> T time(Timer timer, Supplier<T> supplier) {
        long start = System.nanoTime();
        try {
            return supplier.get();
        } finally {
            timer.record(System.nanoTime() - start, TimeUnit.NANOSECONDS);
        }
    }
}
