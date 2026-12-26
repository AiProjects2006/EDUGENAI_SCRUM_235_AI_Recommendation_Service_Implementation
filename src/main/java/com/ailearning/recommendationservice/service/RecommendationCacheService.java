package com.ailearning.recommendationservice.service;

import com.ailearning.recommendationservice.config.RecommendationProperties;
import com.ailearning.recommendationservice.dto.response.RecommendationBundleResponse;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.connection.RedisConnection;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Slf4j
@Service
public class RecommendationCacheService {

    private static final String KEY_PREFIX = "rec:user:";
    private static final String KEY_SUFFIX = ":v1";

    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;
    private final RecommendationProperties properties;

    public RecommendationCacheService(
            @Autowired(required = false) StringRedisTemplate redisTemplate,
            ObjectMapper objectMapper,
            RecommendationProperties properties
    ) {
        this.redisTemplate = redisTemplate;
        this.objectMapper = objectMapper;
        this.properties = properties;
    }

    public static String bundleKey(Long userId) {
        return KEY_PREFIX + userId + KEY_SUFFIX;
    }

    public Optional<RecommendationBundleResponse> getCachedBundle(Long userId) {
        if (userId == null || redisTemplate == null) {
            return Optional.empty();
        }
        String key = bundleKey(userId);
        try {
            String raw = redisTemplate.opsForValue().get(key);
            if (raw == null || raw.isBlank()) {
                return Optional.empty();
            }
            RecommendationBundleResponse bundle = objectMapper.readValue(raw, RecommendationBundleResponse.class);
            bundle.setCacheHit(true);
            return Optional.of(bundle);
        } catch (JsonProcessingException ex) {
            log.warn("Corrupt Redis bundle for key [{}], evicting entry: {}", key, ex.getMessage());
            invalidateUserCache(userId);
            return Optional.empty();
        } catch (Exception ex) {
            log.warn("Redis GET failed for key [{}]: {}", key, ex.getMessage());
            return Optional.empty();
        }
    }

    public void cacheBundle(RecommendationBundleResponse bundle) {
        long ttl = properties.getCache() != null ? properties.getCache().getTtlSeconds() : 900L;
        cacheBundle(bundle, ttl);
    }

    public void cacheBundle(RecommendationBundleResponse bundle, long ttlSeconds) {
        if (bundle == null || bundle.getUserId() == null || redisTemplate == null) {
            return;
        }
        long effectiveTtl = Math.max(1L, ttlSeconds);
        String key = bundleKey(bundle.getUserId());
        try {
            String json = objectMapper.writeValueAsString(bundle);
            redisTemplate.opsForValue().set(key, json, Duration.ofSeconds(effectiveTtl));
            log.debug("Cached recommendation bundle [{}] with TTL={}s", key, effectiveTtl);
        } catch (JsonProcessingException ex) {
            log.warn("Failed to serialize recommendation bundle for userId={}: {}", bundle.getUserId(), ex.getMessage());
        } catch (Exception ex) {
            log.warn("Redis SET failed for key [{}]: {}", key, ex.getMessage());
        }
    }

    public void invalidateUserCache(Long userId) {
        if (userId == null || redisTemplate == null) {
            return;
        }
        String key = bundleKey(userId);
        try {
            redisTemplate.delete(key);
            log.debug("Invalidated recommendation cache [{}]", key);
        } catch (Exception ex) {
            log.warn("Redis DELETE failed for key [{}]: {}", key, ex.getMessage());
        }
    }

    public void invalidateUsersCache(Collection<Long> userIds) {
        if (userIds == null || userIds.isEmpty() || redisTemplate == null) {
            return;
        }
        List<String> keys = userIds.stream()
                .filter(id -> id != null)
                .map(RecommendationCacheService::bundleKey)
                .distinct()
                .toList();
        if (keys.isEmpty()) {
            return;
        }
        try {
            redisTemplate.delete(keys);
            log.debug("Invalidated {} recommendation cache entries", keys.size());
        } catch (Exception ex) {
            log.warn("Redis batch DELETE failed: {}", ex.getMessage());
        }
    }

    public boolean isRedisHealthy() {
        if (redisTemplate == null) {
            return false;
        }
        RedisConnectionFactory factory = redisTemplate.getConnectionFactory();
        if (factory == null) {
            return false;
        }
        try (RedisConnection connection = factory.getConnection()) {
            return "PONG".equalsIgnoreCase(connection.ping());
        } catch (Exception ex) {
            log.debug("Redis health ping failed: {}", ex.getMessage());
            return false;
        }
    }
}
