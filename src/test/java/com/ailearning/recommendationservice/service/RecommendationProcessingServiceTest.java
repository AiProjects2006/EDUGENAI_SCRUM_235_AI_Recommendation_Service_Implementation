package com.ailearning.recommendationservice.service;

import com.ailearning.recommendationservice.client.PersonalizedRecommendationToolClient;
import com.ailearning.recommendationservice.dto.request.ActivityCompletedEvent;
import com.ailearning.recommendationservice.dto.request.ClientContextPayload;
import com.ailearning.recommendationservice.dto.request.RecommendationFeedbackRequest;
import com.ailearning.recommendationservice.dto.response.CacheInvalidationResponse;
import com.ailearning.recommendationservice.dto.response.FeedbackResponse;
import com.ailearning.recommendationservice.dto.response.LearningProfileAnalysisDto;
import com.ailearning.recommendationservice.dto.response.RecommendationBundleResponse;
import com.ailearning.recommendationservice.dto.response.RecommendationCandidateDto;
import com.ailearning.recommendationservice.dto.response.RecommendationToolOutputDto;
import com.ailearning.recommendationservice.dto.response.SavedProfileResponse;
import com.ailearning.recommendationservice.dto.response.StudentLearningProfileDto;
import com.ailearning.recommendationservice.enums.FeedbackAction;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataRetrievalFailureException;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RecommendationProcessingServiceTest {

    @Mock
    private PersonalizedRecommendationToolClient toolClient;

    @Mock
    private RecommendationPersistenceService persistenceService;

    @Mock
    private RecommendationCacheService cacheService;

    private RecommendationProcessingService processingService;

    @BeforeEach
    void setUp() {
        processingService = new RecommendationProcessingService(
                toolClient,
                persistenceService,
                cacheService
        );
    }

    private RecommendationToolOutputDto sampleToolOutput(Long userId) {
        RecommendationCandidateDto c1 = RecommendationCandidateDto.builder()
                .recommendationId("activity-301")
                .itemType("ACTIVITY")
                .actionType("RETRY_MAP")
                .title("Fractions Practice")
                .subject("Mathematics")
                .priorityScore(92.0)
                .rank(1)
                .build();
        RecommendationCandidateDto c2 = RecommendationCandidateDto.builder()
                .recommendationId("course-102")
                .itemType("COURSE")
                .actionType("ENROLL")
                .title("Starter Fractions")
                .subject("Mathematics")
                .priorityScore(85.0)
                .rank(2)
                .build();
        RecommendationCandidateDto c3 = RecommendationCandidateDto.builder()
                .recommendationId("tip-ict-1")
                .itemType("STUDY_TIP")
                .actionType("STUDY_TIP")
                .title("Try 10-minute blocks")
                .subject("ICT")
                .priorityScore(70.0)
                .rank(3)
                .build();

        return RecommendationToolOutputDto.builder()
                .userId(userId)
                .generatedAt("2026-11-30T15:00:00Z")
                .mascotTip("Practice fractions next!")
                .profile(StudentLearningProfileDto.builder()
                        .userId(userId)
                        .studentName("Nethmi")
                        .averageScore(78.5)
                        .starsEarned(25)
                        .build())
                .analysis(LearningProfileAnalysisDto.builder()
                        .performanceTier("DEVELOPING")
                        .weakSubjects(List.of("Mathematics"))
                        .build())
                .recommendations(List.of(c1, c2, c3))
                .recommendedCourses(List.of(c2))
                .recommendedActivities(List.of(c1))
                .studyTips(List.of(c3))
                .sourceHealth(Map.of("tool", "ok"))
                .build();
    }

    @Test
    void getRecommendationsReturnsCachedBundleWithoutCallingTool() {
        RecommendationBundleResponse cached = RecommendationBundleResponse.builder()
                .userId(42L)
                .mascotTip("Cached tip")
                .cacheHit(true)
                .build();
        when(cacheService.getCachedBundle(42L)).thenReturn(Optional.of(cached));

        RecommendationBundleResponse result = processingService.getRecommendations(42L, false, "Bearer jwt-1");

        assertThat(result.getCacheHit()).isTrue();
        assertThat(result.getMascotTip()).isEqualTo("Cached tip");
        verifyNoInteractions(toolClient, persistenceService);
    }

    @Test
    void getRecommendationsFiltersDismissedIdsReindexesRanksPersistsAndWarmsCache() {
        when(cacheService.getCachedBundle(42L)).thenReturn(Optional.empty());
        when(persistenceService.getDismissedRecommendationIds(42L)).thenReturn(Set.of("course-102"));
        when(toolClient.generateWithOutcome(42L, null, "Bearer jwt-1"))
                .thenReturn(new PersonalizedRecommendationToolClient.ToolCallOutcome(
                        sampleToolOutput(42L),
                        false,
                        null
                ));

        RecommendationBundleResponse result = processingService.getRecommendations(42L, false, "Bearer jwt-1");

        assertThat(result.getCacheHit()).isFalse();
        assertThat(result.getFallbackMode()).isFalse();
        assertThat(result.getStorageBackend()).isEqualTo("mysql");
        assertThat(result.getRecommendations())
                .extracting(RecommendationCandidateDto::getRecommendationId, RecommendationCandidateDto::getRank)
                .containsExactly(
                        org.assertj.core.groups.Tuple.tuple("activity-301", 1),
                        org.assertj.core.groups.Tuple.tuple("tip-ict-1", 2)
                );
        assertThat(result.getRecommendedCourses()).isEmpty();
        assertThat(result.getRecommendedActivities())
                .extracting(RecommendationCandidateDto::getRecommendationId, RecommendationCandidateDto::getRank)
                .containsExactly(org.assertj.core.groups.Tuple.tuple("activity-301", 1));
        assertThat(result.getStudyTips())
                .extracting(RecommendationCandidateDto::getRecommendationId, RecommendationCandidateDto::getRank)
                .containsExactly(org.assertj.core.groups.Tuple.tuple("tip-ict-1", 2));

        ArgumentCaptor<RecommendationToolOutputDto> persistedCaptor =
                ArgumentCaptor.forClass(RecommendationToolOutputDto.class);
        verify(persistenceService).saveBundle(persistedCaptor.capture());
        assertThat(persistedCaptor.getValue().getRecommendations())
                .extracting(RecommendationCandidateDto::getRecommendationId)
                .containsExactly("activity-301", "tip-ict-1");

        verify(cacheService).cacheBundle(result);
    }

    @Test
    void getRecommendationsBypassesCacheWhenRefreshTrueAndSkipsCacheWarmUpOnFallback() {
        when(persistenceService.getDismissedRecommendationIds(42L)).thenReturn(Set.of());
        when(toolClient.generateWithOutcome(42L, null, null))
                .thenReturn(new PersonalizedRecommendationToolClient.ToolCallOutcome(
                        sampleToolOutput(42L),
                        true,
                        "Tool offline"
                ));

        RecommendationBundleResponse result = processingService.getRecommendations(42L, true);

        verify(cacheService, never()).getCachedBundle(any());
        verify(persistenceService).saveBundle(any());
        verify(cacheService, never()).cacheBundle(any());
        assertThat(result.getFallbackMode()).isTrue();
        assertThat(result.getCacheHit()).isFalse();
    }

    @Test
    void generateAndStoreHonorsCacheWithoutLiveSignalsAndRecomputesWithLiveSignals() {
        RecommendationBundleResponse cached = RecommendationBundleResponse.builder()
                .userId(42L)
                .cacheHit(true)
                .build();
        when(cacheService.getCachedBundle(42L)).thenReturn(Optional.of(cached));

        ClientContextPayload emptyContext = ClientContextPayload.builder().forceRefresh(false).build();
        RecommendationBundleResponse reused = processingService.generateAndStore(42L, emptyContext, "Bearer jwt-1");
        assertThat(reused.getCacheHit()).isTrue();
        verifyNoInteractions(toolClient);

        ClientContextPayload liveContext = ClientContextPayload.builder()
                .starsEarned(30)
                .subjectProgress(Map.of("Mathematics", 55))
                .forceRefresh(false)
                .build();
        when(persistenceService.getDismissedRecommendationIds(42L)).thenReturn(Set.of());
        when(toolClient.generateWithOutcome(42L, liveContext, "Bearer jwt-1"))
                .thenReturn(new PersonalizedRecommendationToolClient.ToolCallOutcome(
                        sampleToolOutput(42L),
                        false,
                        null
                ));

        RecommendationBundleResponse fresh = processingService.generateAndStore(42L, liveContext, "Bearer jwt-1");
        assertThat(fresh.getCacheHit()).isFalse();
        verify(toolClient).generateWithOutcome(42L, liveContext, "Bearer jwt-1");
        verify(cacheService).cacheBundle(fresh);
    }

    @Test
    void getProfileAndAnalysisReadsDbFirstAndComputesOnColdStart() {
        SavedProfileResponse saved = SavedProfileResponse.builder()
                .userId(42L)
                .mascotTip("Saved mascot tip")
                .build();
        when(persistenceService.getSavedProfile(42L)).thenReturn(Optional.of(saved));

        SavedProfileResponse warmProfile = processingService.getProfileAndAnalysis(42L);
        assertThat(warmProfile.getMascotTip()).isEqualTo("Saved mascot tip");
        verifyNoInteractions(toolClient);

        when(persistenceService.getSavedProfile(77L))
                .thenReturn(Optional.empty())
                .thenReturn(Optional.of(SavedProfileResponse.builder().userId(77L).mascotTip("Generated tip").build()));
        when(persistenceService.getDismissedRecommendationIds(77L)).thenReturn(Set.of());
        when(toolClient.generateWithOutcome(77L, null, "Bearer jwt-77"))
                .thenReturn(new PersonalizedRecommendationToolClient.ToolCallOutcome(
                        sampleToolOutput(77L),
                        false,
                        null
                ));

        SavedProfileResponse coldProfile = processingService.getProfileAndAnalysis(77L, "Bearer jwt-77");
        assertThat(coldProfile.getMascotTip()).isEqualTo("Generated tip");
        verify(persistenceService).saveBundle(any());
        verify(cacheService).cacheBundle(any());
    }

    @Test
    void recordFeedbackInvalidatesCacheOnlyForDismissedAndCompletedActions() {
        RecommendationFeedbackRequest dismissedReq = RecommendationFeedbackRequest.builder()
                .action(FeedbackAction.DISMISSED)
                .build();
        when(persistenceService.recordFeedback("course-102", dismissedReq, null)).thenReturn(Optional.of(42L));

        FeedbackResponse dismissedResp = processingService.recordFeedback("course-102", dismissedReq, null);
        assertThat(dismissedResp.getStatus()).isEqualTo("RECORDED");
        assertThat(dismissedResp.getUserId()).isEqualTo(42L);
        verify(cacheService).invalidateUserCache(42L);

        RecommendationFeedbackRequest clickedReq = RecommendationFeedbackRequest.builder()
                .action(FeedbackAction.CLICKED)
                .build();
        when(persistenceService.recordFeedback("activity-301", clickedReq, 42L)).thenReturn(Optional.of(42L));

        FeedbackResponse clickedResp = processingService.recordFeedback("activity-301", clickedReq, 42L);
        assertThat(clickedResp.getAction()).isEqualTo(FeedbackAction.CLICKED);
        verify(cacheService).invalidateUserCache(eq(42L)); // still only called once total

        RecommendationFeedbackRequest completedReq = RecommendationFeedbackRequest.builder()
                .action(FeedbackAction.COMPLETED)
                .rating(5)
                .build();
        when(persistenceService.recordFeedback("activity-301", completedReq, 77L)).thenReturn(Optional.of(77L));

        processingService.recordFeedback("activity-301", completedReq, 77L);
        verify(cacheService).invalidateUserCache(77L);
    }

    @Test
    void handleActivityCompletedInvalidatesUserCacheAndValidatesUserId() {
        ActivityCompletedEvent event = ActivityCompletedEvent.builder()
                .userId(42L)
                .activityId(301L)
                .subjectName("Mathematics")
                .scorePercentage(90.0)
                .source("MAP")
                .build();

        CacheInvalidationResponse response = processingService.handleActivityCompleted(event);
        assertThat(response.getStatus()).isEqualTo("CACHE_INVALIDATED");
        assertThat(response.getUserId()).isEqualTo(42L);
        assertThat(response.getCacheKey()).isEqualTo("rec:user:42:v1");
        verify(cacheService).invalidateUserCache(42L);

        assertThatThrownBy(() -> processingService.handleActivityCompleted(ActivityCompletedEvent.builder().build()))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void degradesGracefullyWhenDbThrowsDuringCompute() {
        when(cacheService.getCachedBundle(42L)).thenReturn(Optional.empty());
        when(persistenceService.getDismissedRecommendationIds(42L))
                .thenThrow(new DataRetrievalFailureException("MySQL unavailable"));
        when(toolClient.generateWithOutcome(42L, null, null))
                .thenReturn(new PersonalizedRecommendationToolClient.ToolCallOutcome(
                        sampleToolOutput(42L),
                        false,
                        null
                ));
        org.mockito.Mockito.doThrow(new DataRetrievalFailureException("MySQL write error"))
                .when(persistenceService).saveBundle(any());

        RecommendationBundleResponse response = processingService.getRecommendations(42L, false);

        assertThat(response.getStorageBackend()).isEqualTo("cache-only");
        assertThat(response.getRecommendations()).hasSize(3);
        verify(cacheService).cacheBundle(response);
    }
}
