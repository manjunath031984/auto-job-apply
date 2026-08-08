package com.autojobapply.common.metrics;

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class AppMetricsTest {

    @Test
    void incrementsDomainCounters() {
        AppMetrics metrics = new AppMetrics(new SimpleMeterRegistry());
        metrics.ragQuery();
        metrics.ragFailure();
        metrics.aiFailure();
        metrics.aiSuccess();
        metrics.applicationCreated();
        metrics.applicationSubmitted();
        metrics.applicationTransitionRejected();
        metrics.cacheHit();
        metrics.cacheMiss();
        metrics.cacheFallback();
        metrics.redisFailure();
        metrics.recordApiMillis(12);
        assertThat(metrics.timeApi(() -> 7)).isEqualTo(7);
        assertThat(metrics.registry().find("aja.rag.queries").counter()).isNotNull();
        assertThat(metrics.registry().find("aja.application.submitted").counter().count()).isEqualTo(1.0);
    }
}
