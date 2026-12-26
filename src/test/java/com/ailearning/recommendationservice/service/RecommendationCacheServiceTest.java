package com.ailearning.recommendationservice.service;

import com.ailearning.recommendationservice.config.RecommendationProperties;
import com.ailearning.recommendationservice.dto.response.RecommendationBundleResponse;
import com.ailearning.recommendationservice.dto.response.RecommendationCandidateDto;
import com.ailearning.recommendationservice.dto.response.StudentLearningProfileDto;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.data.redis.connection.RedisConnection;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import java.time.Duration;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RecommendationCacheServiceTest {

    @Mock
    private StringRedisTemplate redisTemplate;

    @Mock
    private ValueOperations<String, String> valueOperations;

    @Mock
    private RedisConnectionFactory connectionFactory;

    @Mock
    private RedisConnection redisConnection;

    private ObjectMapper objectMapper;
    private RecommendationProperties properties;
    private RecommendationCacheService cacheService;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        properties = new RecommendationProperties();
        properties.getCache().setTtlSeconds(900L);
        lenient().when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        cacheService = new RecommendationCacheService(redisTemplate, objectMapper, properties);
    }

    @Test
    void usesExpectedVersionedKeyAndRoundTripsBundleWithTtl() throws Exception {
        assertThat(RecommendationCacheService.bundleKey(42L)).isEqualTo("rec:user:42:v1");

        RecommendationBundleResponse bundle = RecommendationBundleResponse.builder()
                .userId(42L)
                .generatedAt("2026-11-30T12:00:00Z")
                .mascotTip("Try Fractions next!")
                .profile(StudentLearningProfileDto.builder().userId(42L).studentName("Nethmi").build())
                .recommendations(List.of(RecommendationCandidateDto.builder()
                        .recommendationId("map-activity-301")
                        .itemType("ACTIVITY")
                        .actionType("RETRY_MAP")
                        .title("Half & Quarter Quiz")
                        .rank(1)
                        .build()))
                .cacheHit(false)
                .build();

        String serialized = objectMapper.writeValueAsString(bundle);
        when(valueOperations.get("rec:user:42:v1")).thenReturn(serialized);

        cacheService.cacheBundle(bundle);
        verify(valueOperations).set(eq("rec:user:42:v1"), any(String.class), eq(Duration.ofSeconds(900)));

        Optional<RecommendationBundleResponse> cached = cacheService.getCachedBundle(42L);
        assertThat(cached).isPresent();
        assertThat(cached.get().getCacheHit()).isTrue();
        assertThat(cached.get().getUserId()).isEqualTo(42L);
        assertThat(cached.get().getRecommendations()).hasSize(1);
    }

    @Test
    void invalidatesSingleAndMultipleUserKeys() {
        cacheService.invalidateUserCache(42L);
        verify(redisTemplate).delete("rec:user:42:v1");

        cacheService.invalidateUsersCache(List.of(42L, 77L));
        verify(redisTemplate).delete(List.of("rec:user:42:v1", "rec:user:77:v1"));
    }

    @Test
    void degradesGracefullyWhenRedisUnavailableOrPayloadCorrupt() {
        when(valueOperations.get("rec:user:42:v1"))
                .thenThrow(new DataAccessResourceFailureException("Redis down"));
        assertThat(cacheService.getCachedBundle(42L)).isEmpty();

        doThrow(new DataAccessResourceFailureException("Redis down"))
                .when(valueOperations).set(eq("rec:user:42:v1"), any(String.class), any(Duration.class));
        cacheService.cacheBundle(RecommendationBundleResponse.builder().userId(42L).build(), 60L);

        // Corrupt JSON triggers self-healing invalidation
        when(valueOperations.get("rec:user:77:v1")).thenReturn("{invalid-json");
        assertThat(cacheService.getCachedBundle(77L)).isEmpty();
        verify(redisTemplate).delete("rec:user:77:v1");

        // Health ping checks connection cleanly
        when(redisTemplate.getConnectionFactory()).thenReturn(connectionFactory);
        when(connectionFactory.getConnection()).thenReturn(redisConnection);
        when(redisConnection.ping()).thenReturn("PONG");
        assertThat(cacheService.isRedisHealthy()).isTrue();
    }
}
