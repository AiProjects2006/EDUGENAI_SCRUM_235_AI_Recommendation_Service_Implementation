package com.ailearning.recommendationservice.service;

import com.ailearning.recommendationservice.client.PersonalizedRecommendationToolClient;
import com.ailearning.recommendationservice.client.RecommendationToolFallbackFactory;
import com.ailearning.recommendationservice.config.RecommendationProperties;
import com.ailearning.recommendationservice.dto.request.ActivityCompletedEvent;
import com.ailearning.recommendationservice.dto.request.RecommendationFeedbackRequest;
import com.ailearning.recommendationservice.dto.response.CacheInvalidationResponse;
import com.ailearning.recommendationservice.dto.response.RecommendationBundleResponse;
import com.ailearning.recommendationservice.dto.response.RecommendationCandidateDto;
import com.ailearning.recommendationservice.dto.response.RecommendationToolOutputDto;
import com.ailearning.recommendationservice.dto.response.StudentLearningProfileDto;
import com.ailearning.recommendationservice.enums.FeedbackAction;
import com.ailearning.recommendationservice.repository.RecommendationFeedbackRepository;
import com.ailearning.recommendationservice.repository.RecommendationRepository;
import com.ailearning.recommendationservice.repository.StudentLearningProfileRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.client.ExpectedCount.times;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

@SpringBootTest
class RecommendationProcessingIntegrationTest {

    @Autowired
    private RecommendationPersistenceService persistenceService;

    @Autowired
    private RecommendationRepository recommendationRepository;

    @Autowired
    private RecommendationFeedbackRepository feedbackRepository;

    @Autowired
    private StudentLearningProfileRepository profileRepository;

    @Autowired
    private ObjectMapper objectMapper;

    private Map<String, String> redisStore;
    private MockRestServiceServer toolServer;
    private RecommendationProcessingService processingService;

    @BeforeEach
    void setUp() {
        feedbackRepository.deleteAll();
        recommendationRepository.deleteAll();
        profileRepository.deleteAll();

        redisStore = new ConcurrentHashMap<>();
        StringRedisTemplate redisTemplate = mock(StringRedisTemplate.class);
        @SuppressWarnings("unchecked")
        ValueOperations<String, String> valueOps = mock(ValueOperations.class);
        when(redisTemplate.opsForValue()).thenReturn(valueOps);
        when(valueOps.get(anyString())).thenAnswer(inv -> redisStore.get(inv.<String>getArgument(0)));
        doAnswer(inv -> {
            redisStore.put(inv.getArgument(0), inv.getArgument(1));
            return null;
        }).when(valueOps).set(anyString(), anyString(), any(Duration.class));
        when(redisTemplate.delete(anyString())).thenAnswer(inv -> redisStore.remove(inv.<String>getArgument(0)) != null);

        RecommendationProperties properties = new RecommendationProperties();
        properties.getTool().setBaseUrl("http://localhost:8001");
        properties.getCache().setTtlSeconds(900L);

        RecommendationCacheService cacheService = new RecommendationCacheService(redisTemplate, objectMapper, properties);

        RestClient.Builder builder = RestClient.builder().baseUrl("http://localhost:8001");
        toolServer = MockRestServiceServer.bindTo(builder).build();
        PersonalizedRecommendationToolClient toolClient = new PersonalizedRecommendationToolClient(
                builder,
                properties,
                new RecommendationToolFallbackFactory()
        );

        processingService = new RecommendationProcessingService(toolClient, persistenceService, cacheService);
    }

    @Test
    void endToEndFlowWarmsCacheFiltersDismissedAcrossRegenerationAndInvalidatesOnCompletion() throws Exception {
        RecommendationToolOutputDto toolPayload = RecommendationToolOutputDto.builder()
                .userId(42L)
                .generatedAt("2026-11-30T16:00:00Z")
                .mascotTip("Try Fractions next!")
                .profile(StudentLearningProfileDto.builder()
                        .userId(42L)
                        .studentName("Nethmi")
                        .averageScore(74.0)
                        .starsEarned(25)
                        .build())
                .recommendations(List.of(
                        RecommendationCandidateDto.builder()
                                .recommendationId("map-activity-301")
                                .itemType("ACTIVITY")
                                .actionType("RETRY_MAP")
                                .title("Fractions Practice")
                                .priorityScore(94.0)
                                .rank(1)
                                .build(),
                        RecommendationCandidateDto.builder()
                                .recommendationId("course-102")
                                .itemType("COURSE")
                                .actionType("ENROLL")
                                .title("Starter Fractions")
                                .priorityScore(85.0)
                                .rank(2)
                                .build()
                ))
                .recommendedCourses(List.of(
                        RecommendationCandidateDto.builder()
                                .recommendationId("course-102")
                                .itemType("COURSE")
                                .actionType("ENROLL")
                                .title("Starter Fractions")
                                .rank(2)
                                .build()
                ))
                .recommendedActivities(List.of(
                        RecommendationCandidateDto.builder()
                                .recommendationId("map-activity-301")
                                .itemType("ACTIVITY")
                                .actionType("RETRY_MAP")
                                .title("Fractions Practice")
                                .rank(1)
                                .build()
                ))
                .build();

        toolServer.expect(times(2), requestTo("http://localhost:8001/api/v1/recommendations/user/42/generate"))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withSuccess(objectMapper.writeValueAsString(toolPayload), MediaType.APPLICATION_JSON));

        // 1. Cold read: calls Python tool, saves to H2 DB, warms Redis cache
        RecommendationBundleResponse first = processingService.getRecommendations(42L, false);
        assertThat(first.getCacheHit()).isFalse();
        assertThat(first.getRecommendations()).hasSize(2);
        assertThat(redisStore).containsKey("rec:user:42:v1");

        // 2. Warm read: served from Redis without invoking toolServer again
        RecommendationBundleResponse cached = processingService.getRecommendations(42L, false);
        assertThat(cached.getCacheHit()).isTrue();
        assertThat(cached.getRecommendations()).hasSize(2);

        // 3. Dismiss course-102 -> persisted in DB and Redis cache invalidated
        processingService.recordFeedback(
                "course-102",
                RecommendationFeedbackRequest.builder().action(FeedbackAction.DISMISSED).build(),
                42L
        );
        assertThat(redisStore).doesNotContainKey("rec:user:42:v1");
        assertThat(persistenceService.getDismissedRecommendationIds(42L)).containsExactly("course-102");

        // 4. Refresh -> tool returns both items, but Stage 4 filters course-102 and re-ranks map-activity-301
        RecommendationBundleResponse afterDismiss = processingService.getRecommendations(42L, false);
        assertThat(afterDismiss.getCacheHit()).isFalse();
        assertThat(afterDismiss.getRecommendations())
                .extracting(RecommendationCandidateDto::getRecommendationId, RecommendationCandidateDto::getRank)
                .containsExactly(org.assertj.core.groups.Tuple.tuple("map-activity-301", 1));
        assertThat(afterDismiss.getRecommendedCourses()).isEmpty();
        assertThat(redisStore).containsKey("rec:user:42:v1");

        // 5. Activity completed event -> Redis cache invalidated
        CacheInvalidationResponse invalidation = processingService.handleActivityCompleted(
                ActivityCompletedEvent.builder().userId(42L).activityId(301L).source("MAP").build()
        );
        assertThat(invalidation.getStatus()).isEqualTo("CACHE_INVALIDATED");
        assertThat(redisStore).doesNotContainKey("rec:user:42:v1");

        toolServer.verify();
    }
}
