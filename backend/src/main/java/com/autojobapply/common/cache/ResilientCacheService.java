package com.autojobapply.common.cache;

import com.autojobapply.common.metrics.AppMetrics;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Redis-backed cache with in-memory graceful fallback when Redis is unavailable.
 * Never stores JWTs, API keys, or raw resume content.
 */
@Service
public class ResilientCacheService {

    private static final Logger log = LoggerFactory.getLogger(ResilientCacheService.class);

    private final ObjectProvider<StringRedisTemplate> redisTemplateProvider;
    private final ObjectMapper objectMapper;
    private final AppMetrics appMetrics;
    private final ConcurrentHashMap<String, LocalEntry> local = new ConcurrentHashMap<>();

    public ResilientCacheService(
            ObjectProvider<StringRedisTemplate> redisTemplateProvider,
            ObjectMapper objectMapper,
            AppMetrics appMetrics
    ) {
        this.redisTemplateProvider = redisTemplateProvider;
        this.objectMapper = objectMapper;
        this.appMetrics = appMetrics;
    }

    public <T> Optional<T> get(String key, Class<T> type) {
        Optional<String> raw = getRaw(key);
        if (raw.isEmpty()) {
            return Optional.empty();
        }
        try {
            return Optional.ofNullable(objectMapper.readValue(raw.get(), type));
        } catch (Exception ex) {
            evict(key);
            return Optional.empty();
        }
    }

    public <T> Optional<T> get(String key, TypeReference<T> type) {
        Optional<String> raw = getRaw(key);
        if (raw.isEmpty()) {
            return Optional.empty();
        }
        try {
            return Optional.ofNullable(objectMapper.readValue(raw.get(), type));
        } catch (Exception ex) {
            evict(key);
            return Optional.empty();
        }
    }

    private Optional<String> getRaw(String key) {
        StringRedisTemplate redis = redisTemplateProvider.getIfAvailable();
        if (redis != null) {
            try {
                String raw = redis.opsForValue().get(key);
                if (raw != null) {
                    appMetrics.cacheHit();
                    return Optional.of(raw);
                }
            } catch (Exception ex) {
                appMetrics.redisFailure();
                appMetrics.cacheFallback();
                log.warn("Redis GET failed; using local fallback keyHash={}", Integer.toHexString(key.hashCode()));
            }
        }
        LocalEntry entry = local.get(key);
        if (entry != null && entry.expiresAt().isAfter(Instant.now())) {
            appMetrics.cacheHit();
            return Optional.of(entry.payload());
        } else if (entry != null) {
            local.remove(key);
        }
        appMetrics.cacheMiss();
        return Optional.empty();
    }

    public void put(String key, Object value, Duration ttl) {
        String payload;
        try {
            payload = objectMapper.writeValueAsString(value);
        } catch (Exception ex) {
            log.warn("Cache serialization failed keyHash={}", Integer.toHexString(key.hashCode()));
            return;
        }
        Duration effectiveTtl = ttl == null || ttl.isNegative() || ttl.isZero() ? Duration.ofMinutes(5) : ttl;
        StringRedisTemplate redis = redisTemplateProvider.getIfAvailable();
        if (redis != null) {
            try {
                redis.opsForValue().set(key, payload, effectiveTtl);
                local.put(key, new LocalEntry(payload, Instant.now().plus(effectiveTtl)));
                return;
            } catch (Exception ex) {
                appMetrics.redisFailure();
                appMetrics.cacheFallback();
                log.warn("Redis SET failed; storing locally keyHash={}", Integer.toHexString(key.hashCode()));
            }
        } else {
            appMetrics.cacheFallback();
        }
        local.put(key, new LocalEntry(payload, Instant.now().plus(effectiveTtl)));
    }

    public void evict(String key) {
        local.remove(key);
        StringRedisTemplate redis = redisTemplateProvider.getIfAvailable();
        if (redis != null) {
            try {
                redis.delete(key);
            } catch (Exception ex) {
                appMetrics.redisFailure();
                log.warn("Redis DELETE failed keyHash={}", Integer.toHexString(key.hashCode()));
            }
        }
    }

    public void clearLocal() {
        local.clear();
    }

    private record LocalEntry(String payload, Instant expiresAt) {
    }
}
