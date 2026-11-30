package com.ailearning.recommendationservice.controller;

import com.ailearning.recommendationservice.dto.request.ActivityCompletedEvent;
import com.ailearning.recommendationservice.dto.request.ClientContextPayload;
import com.ailearning.recommendationservice.dto.request.RecommendationFeedbackRequest;
import com.ailearning.recommendationservice.dto.response.CacheInvalidationResponse;
import com.ailearning.recommendationservice.dto.response.FeedbackResponse;
import com.ailearning.recommendationservice.dto.response.RecommendationBundleResponse;
import com.ailearning.recommendationservice.dto.response.SavedProfileResponse;
import com.ailearning.recommendationservice.service.RecommendationProcessingService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Validated
@RestController
@RequestMapping("/api/v1/recommendations")
@RequiredArgsConstructor
@Tag(name = "Recommendations", description = "Personalized learning recommendations, profiles, feedback, and cache events")
public class RecommendationController {

    private final RecommendationProcessingService processingService;

    @Operation(summary = "Get personalized recommendations for a student")
    @GetMapping("/user/{userId}")
    public ResponseEntity<RecommendationBundleResponse> getRecommendationsForUser(
            @PathVariable @Positive(message = "User ID must be a positive number") Long userId,
            @RequestParam(name = "refresh", defaultValue = "false") boolean refresh,
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorizationHeader
    ) {
        return ResponseEntity.ok(
                processingService.getRecommendations(userId, refresh, authorizationHeader)
        );
    }

    @Operation(summary = "Generate and store personalized recommendations from student context")
    @PostMapping("/user/{userId}/generate")
    public ResponseEntity<RecommendationBundleResponse> generateRecommendationsForUser(
            @PathVariable @Positive(message = "User ID must be a positive number") Long userId,
            @Valid @RequestBody(required = false) ClientContextPayload clientContext,
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorizationHeader
    ) {
        return ResponseEntity.ok(
                processingService.generateAndStore(userId, clientContext, authorizationHeader)
        );
    }

    @Operation(summary = "Get persisted student learning profile and analysis")
    @GetMapping("/user/{userId}/profile")
    public ResponseEntity<SavedProfileResponse> getStudentLearningProfile(
            @PathVariable @Positive(message = "User ID must be a positive number") Long userId,
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorizationHeader
    ) {
        return ResponseEntity.ok(
                processingService.getProfileAndAnalysis(userId, authorizationHeader)
        );
    }

    @Operation(summary = "Record student feedback on a recommendation")
    @PostMapping("/{recommendationId}/feedback")
    public ResponseEntity<FeedbackResponse> submitRecommendationFeedback(
            @PathVariable @NotBlank(message = "Recommendation ID is required") String recommendationId,
            @Valid @RequestBody RecommendationFeedbackRequest request,
            @RequestParam(name = "userId", required = false)
            @Positive(message = "User ID must be a positive number") Long userId
    ) {
        return ResponseEntity.ok(
                processingService.recordFeedback(recommendationId, request, userId)
        );
    }

    @Operation(summary = "Invalidate cached recommendations when an activity is completed")
    @PostMapping("/events/activity-completed")
    public ResponseEntity<CacheInvalidationResponse> onActivityCompleted(
            @Valid @RequestBody ActivityCompletedEvent event
    ) {
        return ResponseEntity.ok(
                processingService.handleActivityCompleted(event)
        );
    }
}
