package com.ailearning.recommendationservice.service;

import com.ailearning.recommendationservice.client.PersonalizedRecommendationToolClient;
import com.ailearning.recommendationservice.dto.request.ActivityCompletedEvent;
import com.ailearning.recommendationservice.dto.request.ClientContextPayload;
import com.ailearning.recommendationservice.dto.request.RecommendationFeedbackRequest;
import com.ailearning.recommendationservice.dto.response.CacheInvalidationResponse;
import com.ailearning.recommendationservice.dto.response.FeedbackResponse;
import com.ailearning.recommendationservice.dto.response.RecommendationBundleResponse;
import com.ailearning.recommendationservice.dto.response.RecommendationCandidateDto;
import com.ailearning.recommendationservice.dto.response.RecommendationToolOutputDto;
import com.ailearning.recommendationservice.dto.response.SavedProfileResponse;
import com.ailearning.recommendationservice.dto.response.StudentLearningProfileDto;
import com.ailearning.recommendationservice.enums.FeedbackAction;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Core Stage 4 orchestrator coordinating Redis bundle cache lookups, sticky
 * dismissed-ID filtering, downstream Python recommendation tool execution,
 * MySQL persistence, cache warm-up, feedback status updates, and invalidation.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RecommendationProcessingService {

    private static final Set<FeedbackAction> CACHE_INVALIDATING_ACTIONS = EnumSet.of(
            FeedbackAction.DISMISSED,
            FeedbackAction.COMPLETED
    );

    private final PersonalizedRecommendationToolClient toolClient;
    private final RecommendationPersistenceService persistenceService;
    private final RecommendationCacheService cacheService;

    public RecommendationBundleResponse getRecommendations(Long userId, boolean refresh) {
        return getRecommendations(userId, refresh, null);
    }

    public RecommendationBundleResponse getRecommendations(
            Long userId,
            boolean refresh,
            String authorizationHeader
    ) {
        requireUserId(userId);
        if (!refresh) {
            Optional<RecommendationBundleResponse> cached = cacheService.getCachedBundle(userId);
            if (cached.isPresent()) {
                log.debug("Serving recommendations from Redis cache for user {}", userId);
                return cached.get();
            }
        }
        return computeFilterPersistAndCache(userId, null, authorizationHeader);
    }

    public RecommendationBundleResponse generateAndStore(
            Long userId,
            ClientContextPayload clientContext
    ) {
        return generateAndStore(userId, clientContext, null);
    }

    public RecommendationBundleResponse generateAndStore(
            Long userId,
            ClientContextPayload clientContext,
            String authorizationHeader
    ) {
        requireUserId(userId);
        boolean forceRefresh = clientContext != null && Boolean.TRUE.equals(clientContext.getForceRefresh());
        boolean hasLiveSignals = hasLiveClientSignals(clientContext);

        if (!forceRefresh && !hasLiveSignals) {
            Optional<RecommendationBundleResponse> cached = cacheService.getCachedBundle(userId);
            if (cached.isPresent()) {
                log.debug("Reusing cached recommendations for generate request without live signals (user {})", userId);
                return cached.get();
            }
        }

        return computeFilterPersistAndCache(userId, clientContext, authorizationHeader);
    }

    public SavedProfileResponse getProfileAndAnalysis(Long userId) {
        return getProfileAndAnalysis(userId, null);
    }

    public SavedProfileResponse getProfileAndAnalysis(Long userId, String authorizationHeader) {
        requireUserId(userId);
        Optional<SavedProfileResponse> saved = loadSavedProfileSafely(userId);
        if (saved.isPresent()) {
            return saved.get();
        }

        RecommendationBundleResponse generated = computeFilterPersistAndCache(userId, null, authorizationHeader);
        return loadSavedProfileSafely(userId).orElseGet(() -> SavedProfileResponse.builder()
                .userId(userId)
                .profile(generated.getProfile())
                .analysis(generated.getAnalysis())
                .mascotTip(generated.getMascotTip())
                .updatedAt(generated.getGeneratedAt())
                .storageBackend(generated.getStorageBackend())
                .build());
    }

    public FeedbackResponse recordFeedback(
            String recommendationId,
            RecommendationFeedbackRequest request,
            Long userId
    ) {
        if (recommendationId == null || recommendationId.isBlank()) {
            throw new IllegalArgumentException("Recommendation ID is required");
        }
        if (request == null || request.getAction() == null) {
            throw new IllegalArgumentException("Feedback action is required");
        }

        Optional<Long> resolvedUserId = persistenceService.recordFeedback(recommendationId, request, userId);
        Long targetUserId = resolvedUserId.orElse(userId);

        if (targetUserId != null && CACHE_INVALIDATING_ACTIONS.contains(request.getAction())) {
            cacheService.invalidateUserCache(targetUserId);
            log.info("Invalidated recommendation cache for user {} after {} feedback on {}",
                    targetUserId, request.getAction(), recommendationId);
        }

        return FeedbackResponse.builder()
                .status("RECORDED")
                .recommendationId(recommendationId)
                .action(request.getAction())
                .userId(targetUserId)
                .build();
    }

    public CacheInvalidationResponse handleActivityCompleted(ActivityCompletedEvent event) {
        if (event == null || event.getUserId() == null) {
            throw new IllegalArgumentException("User ID is required for activity-completed event");
        }
        Long userId = event.getUserId();
        cacheService.invalidateUserCache(userId);
        log.info("Invalidated recommendation cache for user {} after activity completion (activityId={}, source={})",
                userId, event.getActivityId(), event.getSource());

        return CacheInvalidationResponse.builder()
                .status("CACHE_INVALIDATED")
                .userId(userId)
                .cacheKey(RecommendationCacheService.bundleKey(userId))
                .build();
    }

    private RecommendationBundleResponse computeFilterPersistAndCache(
            Long userId,
            ClientContextPayload clientContext,
            String authorizationHeader
    ) {
        Set<String> dismissedIds = loadDismissedIdsSafely(userId);
        PersonalizedRecommendationToolClient.ToolCallOutcome outcome =
                toolClient.generateWithOutcome(userId, clientContext, authorizationHeader);

        RecommendationToolOutputDto filteredOutput = filterDismissedRecommendations(
                userId,
                outcome.output(),
                dismissedIds
        );

        String storageBackend = persistBundleSafely(filteredOutput);
        RecommendationBundleResponse response = RecommendationBundleResponse.fromToolOutput(
                filteredOutput,
                false,
                storageBackend,
                outcome.fallbackUsed()
        );

        // Do not warm Redis with degraded fallback responses so live recovery takes effect immediately.
        if (!outcome.fallbackUsed()) {
            cacheService.cacheBundle(response);
        } else {
            log.warn("Skipping Redis cache warm-up for user {} because tool fallback mode was active ({})",
                    userId, outcome.fallbackReason());
        }

        return response;
    }

    private Set<String> loadDismissedIdsSafely(Long userId) {
        try {
            Set<String> dismissed = persistenceService.getDismissedRecommendationIds(userId);
            return dismissed != null ? dismissed : Set.of();
        } catch (DataAccessException ex) {
            log.warn("Unable to read dismissed recommendation IDs from DB for user {}: {}",
                    userId, ex.getMessage());
            return Set.of();
        }
    }

    private Optional<SavedProfileResponse> loadSavedProfileSafely(Long userId) {
        try {
            return persistenceService.getSavedProfile(userId);
        } catch (DataAccessException ex) {
            log.warn("Unable to read saved profile from DB for user {}: {}", userId, ex.getMessage());
            return Optional.empty();
        }
    }

    private String persistBundleSafely(RecommendationToolOutputDto filteredOutput) {
        try {
            persistenceService.saveBundle(filteredOutput);
            return "mysql";
        } catch (DataAccessException ex) {
            log.warn("Unable to persist recommendation bundle to DB for user {}: {}",
                    filteredOutput.getUserId(), ex.getMessage());
            return "cache-only";
        }
    }

    private RecommendationToolOutputDto filterDismissedRecommendations(
            Long userId,
            RecommendationToolOutputDto rawOutput,
            Set<String> dismissedIds
    ) {
        RecommendationToolOutputDto safeOutput = rawOutput != null
                ? rawOutput
                : RecommendationToolOutputDto.builder().userId(userId).build();

        Map<String, Integer> rankById = new LinkedHashMap<>();
        List<RecommendationCandidateDto> filteredPrimary = filterCandidateList(
                safeOutput.getRecommendations(),
                dismissedIds,
                rankById,
                true
        );

        List<RecommendationCandidateDto> filteredCourses = filterCandidateList(
                safeOutput.getRecommendedCourses(),
                dismissedIds,
                rankById,
                false
        );
        List<RecommendationCandidateDto> filteredActivities = filterCandidateList(
                safeOutput.getRecommendedActivities(),
                dismissedIds,
                rankById,
                false
        );
        List<RecommendationCandidateDto> filteredStudyTips = filterCandidateList(
                safeOutput.getStudyTips(),
                dismissedIds,
                rankById,
                false
        );

        StudentLearningProfileDto profile = safeOutput.getProfile();
        if (profile != null && profile.getUserId() == null) {
            profile.setUserId(userId);
        }

        String generatedAt = hasText(safeOutput.getGeneratedAt())
                ? safeOutput.getGeneratedAt()
                : Instant.now().toString();

        Map<String, String> sourceHealth = safeOutput.getSourceHealth() != null
                ? new LinkedHashMap<>(safeOutput.getSourceHealth())
                : new LinkedHashMap<>();

        return RecommendationToolOutputDto.builder()
                .userId(safeOutput.getUserId() != null ? safeOutput.getUserId() : userId)
                .generatedAt(generatedAt)
                .mascotTip(safeOutput.getMascotTip())
                .profile(profile)
                .analysis(safeOutput.getAnalysis())
                .recommendations(filteredPrimary)
                .recommendedCourses(filteredCourses)
                .recommendedActivities(filteredActivities)
                .studyTips(filteredStudyTips)
                .sourceHealth(sourceHealth)
                .build();
    }

    private List<RecommendationCandidateDto> filterCandidateList(
            List<RecommendationCandidateDto> source,
            Set<String> dismissedIds,
            Map<String, Integer> rankById,
            boolean assignPrimaryRanks
    ) {
        if (source == null || source.isEmpty()) {
            return List.of();
        }
        List<RecommendationCandidateDto> result = new ArrayList<>(source.size());
        for (RecommendationCandidateDto item : source) {
            if (item == null || item.getRecommendationId() == null) {
                continue;
            }
            String recId = item.getRecommendationId();
            if (dismissedIds.contains(recId)) {
                continue;
            }
            int nextRank = assignPrimaryRanks
                    ? result.size() + 1
                    : rankById.getOrDefault(recId, result.size() + 1);
            if (assignPrimaryRanks) {
                rankById.put(recId, nextRank);
            }
            result.add(copyWithRank(item, nextRank));
        }
        return result;
    }

    private RecommendationCandidateDto copyWithRank(RecommendationCandidateDto item, int rank) {
        return RecommendationCandidateDto.builder()
                .recommendationId(item.getRecommendationId())
                .itemType(item.getItemType())
                .actionType(item.getActionType())
                .title(item.getTitle())
                .description(item.getDescription())
                .subject(item.getSubject())
                .gradeLevel(item.getGradeLevel())
                .difficulty(item.getDifficulty())
                .activityType(item.getActivityType())
                .courseId(item.getCourseId())
                .moduleId(item.getModuleId())
                .activityId(item.getActivityId())
                .courseTitle(item.getCourseTitle())
                .moduleTitle(item.getModuleTitle())
                .icon(item.getIcon())
                .targetPath(item.getTargetPath())
                .navigationState(item.getNavigationState() != null ? new LinkedHashMap<>(item.getNavigationState()) : Map.of())
                .reason(item.getReason())
                .tags(item.getTags() != null ? List.copyOf(item.getTags()) : List.of())
                .priorityScore(item.getPriorityScore())
                .rank(rank)
                .scoreBreakdown(item.getScoreBreakdown() != null ? new LinkedHashMap<>(item.getScoreBreakdown()) : Map.of())
                .build();
    }

    private boolean hasLiveClientSignals(ClientContextPayload context) {
        if (context == null) {
            return false;
        }
        return hasText(context.getGradeLevel())
                || hasText(context.getLearningStyle())
                || hasText(context.getDifficultyLevel())
                || hasText(context.getLastSubject())
                || context.getStarsEarned() != null
                || context.getAverageScore() != null
                || context.getMapActivitiesDone() != null
                || context.getPracticeActivitiesDone() != null
                || context.getCurrentStreakDays() != null
                || context.getLastScorePercentage() != null
                || context.getLastModuleId() != null
                || hasEntries(context.getPreferredSubjects())
                || hasEntries(context.getSubjectProgress())
                || hasEntries(context.getCompletedMapActivities())
                || hasEntries(context.getRecentScores())
                || hasEntries(context.getBadges())
                || hasEntries(context.getEnrollments())
                || hasEntries(context.getCourses())
                || hasEntries(context.getModules())
                || hasEntries(context.getActivities());
    }

    private boolean hasEntries(Map<?, ?> map) {
        return map != null && !map.isEmpty();
    }

    private boolean hasEntries(List<?> list) {
        return list != null && !list.isEmpty();
    }

    private boolean hasText(String value) {
        return value != null && !value.isBlank();
    }

    private void requireUserId(Long userId) {
        if (userId == null) {
            throw new IllegalArgumentException("User ID is required");
        }
    }
}
