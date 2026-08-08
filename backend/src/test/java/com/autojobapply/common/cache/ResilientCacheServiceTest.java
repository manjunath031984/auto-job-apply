package com.autojobapply.common.cache;

import com.autojobapply.common.metrics.AppMetrics;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.data.redis.core.StringRedisTemplate;

import java.time.Duration;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ResilientCacheServiceTest {

    private ResilientCacheService cache;

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() {
        ObjectProvider<StringRedisTemplate> missingRedis = mock(ObjectProvider.class);
        when(missingRedis.getIfAvailable()).thenReturn(null);
        cache = new ResilientCacheService(missingRedis, new ObjectMapper(), new AppMetrics(new SimpleMeterRegistry()));
    }

    @Test
    void supportsHitMissExpirationAndFallbackWithoutRedis() throws InterruptedException {
        assertThat(cache.get("k1", String.class)).isEmpty();

        cache.put("k1", "hello", Duration.ofMillis(250));
        assertThat(cache.get("k1", String.class)).contains("hello");

        Thread.sleep(350);
        assertThat(cache.get("k1", String.class)).isEmpty();

        cache.put("k2", Map.of("a", 1), Duration.ofMinutes(1));
        Optional<Map> value = cache.get("k2", Map.class);
        assertThat(value).isPresent();
        assertThat(value.get().get("a")).isEqualTo(1);

        cache.evict("k2");
        assertThat(cache.get("k2", Map.class)).isEmpty();
    }
}
