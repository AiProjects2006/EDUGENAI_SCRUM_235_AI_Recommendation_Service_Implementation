package com.ailearning.recommendationservice.controller;

import com.ailearning.recommendationservice.config.CorsConfig;
import com.ailearning.recommendationservice.dto.request.ActivityCompletedEvent;
import com.ailearning.recommendationservice.dto.request.ClientContextPayload;
import com.ailearning.recommendationservice.dto.response.CacheInvalidationResponse;
import com.ailearning.recommendationservice.dto.response.FeedbackResponse;
import com.ailearning.recommendationservice.dto.response.LearningProfileAnalysisDto;
import com.ailearning.recommendationservice.dto.response.RecommendationBundleResponse;
import com.ailearning.recommendationservice.dto.response.RecommendationCandidateDto;
import com.ailearning.recommendationservice.dto.response.SavedProfileResponse;
import com.ailearning.recommendationservice.dto.response.StudentLearningProfileDto;
import com.ailearning.recommendationservice.enums.FeedbackAction;
import com.ailearning.recommendationservice.service.RecommendationProcessingService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.Map;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = RecommendationController.class)
@Import(CorsConfig.class)
class RecommendationControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private RecommendationProcessingService processingService;

    private RecommendationBundleResponse sampleBundle(boolean cacheHit) {
        return RecommendationBundleResponse.builder()
                .userId(42L)
                .generatedAt("2026-11-30T17:00:00Z")
                .mascotTip("Try Fractions next!")
                .cacheHit(cacheHit)
                .storageBackend("mysql")
                .fallbackMode(false)
                .profile(StudentLearningProfileDto.builder()
                        .userId(42L)
                        .studentName("Nethmi")
                        .starsEarned(25)
                        .averageScore(78.0)
                        .build())
                .analysis(LearningProfileAnalysisDto.builder()
                        .performanceTier("DEVELOPING")
                        .weakSubjects(List.of("Mathematics"))
                        .build())
                .recommendations(List.of(RecommendationCandidateDto.builder()
                        .recommendationId("activity-301")
                        .itemType("ACTIVITY")
                        .actionType("RETRY_MAP")
                        .title("Fractions Quest")
                        .priorityScore(93.0)
                        .rank(1)
                        .build()))
                .build();
    }

    @Test
    void getRecommendationsForwardsRefreshAndAuthorizationHeader() throws Exception {
        when(processingService.getRecommendations(42L, true, "Bearer jwt-123"))
                .thenReturn(sampleBundle(false));

        mockMvc.perform(get("/api/v1/recommendations/user/42")
                        .param("refresh", "true")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer jwt-123"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.userId").value(42))
                .andExpect(jsonPath("$.mascotTip").value("Try Fractions next!"))
                .andExpect(jsonPath("$.cacheHit").value(false))
                .andExpect(jsonPath("$.recommendations[0].recommendationId").value("activity-301"));

        verify(processingService).getRecommendations(42L, true, "Bearer jwt-123");
    }

    @Test
    void generateRecommendationsMatchesFrontendPayloadAndAllowsEmptyBody() throws Exception {
        ClientContextPayload payload = ClientContextPayload.builder()
                .studentName("Nethmi")
                .learningStyle("VISUAL")
                .difficultyLevel("ADAPTIVE")
                .starsEarned(25)
                .averageScore(78.0)
                .subjectProgress(Map.of("Mathematics", 55))
                .forceRefresh(true)
                .build();

        when(processingService.generateAndStore(eq(42L), any(ClientContextPayload.class), eq("Bearer jwt-1")))
                .thenReturn(sampleBundle(false));

        mockMvc.perform(post("/api/v1/recommendations/user/42/generate")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer jwt-1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(payload)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.userId").value(42))
                .andExpect(jsonPath("$.recommendations[0].title").value("Fractions Quest"));

        when(processingService.generateAndStore(eq(42L), isNull(), isNull()))
                .thenReturn(sampleBundle(true));

        mockMvc.perform(post("/api/v1/recommendations/user/42/generate"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cacheHit").value(true));
    }

    @Test
    void getProfileFeedbackAndActivityCompletedMatchFrontendContracts() throws Exception {
        SavedProfileResponse savedProfile = SavedProfileResponse.builder()
                .userId(42L)
                .mascotTip("Keep exploring Mathematics!")
                .profile(StudentLearningProfileDto.builder().userId(42L).studentName("Nethmi").build())
                .analysis(LearningProfileAnalysisDto.builder().performanceTier("DEVELOPING").build())
                .storageBackend("mysql")
                .build();
        when(processingService.getProfileAndAnalysis(42L, null)).thenReturn(savedProfile);

        mockMvc.perform(get("/api/v1/recommendations/user/42/profile"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.userId").value(42))
                .andExpect(jsonPath("$.profile.studentName").value("Nethmi"))
                .andExpect(jsonPath("$.analysis.performanceTier").value("DEVELOPING"));

        when(processingService.recordFeedback(eq("course-102"), any(), eq(42L)))
                .thenReturn(FeedbackResponse.builder()
                        .status("RECORDED")
                        .recommendationId("course-102")
                        .action(FeedbackAction.DISMISSED)
                        .userId(42L)
                        .build());

        mockMvc.perform(post("/api/v1/recommendations/course-102/feedback")
                        .param("userId", "42")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"action\":\"DISMISSED\",\"rating\":4}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("RECORDED"))
                .andExpect(jsonPath("$.recommendationId").value("course-102"))
                .andExpect(jsonPath("$.action").value("DISMISSED"))
                .andExpect(jsonPath("$.userId").value(42));

        ActivityCompletedEvent event = ActivityCompletedEvent.builder()
                .userId(42L)
                .activityId(301L)
                .subjectName("Mathematics")
                .scorePercentage(90.0)
                .source("MAP")
                .build();
        when(processingService.handleActivityCompleted(any(ActivityCompletedEvent.class)))
                .thenReturn(CacheInvalidationResponse.builder()
                        .status("CACHE_INVALIDATED")
                        .userId(42L)
                        .cacheKey("rec:user:42:v1")
                        .build());

        mockMvc.perform(post("/api/v1/recommendations/events/activity-completed")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(event)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CACHE_INVALIDATED"))
                .andExpect(jsonPath("$.cacheKey").value("rec:user:42:v1"));
    }

    @Test
    void validatesPathVariablesParametersAndRequestBodiesWithStructuredErrors() throws Exception {
        mockMvc.perform(get("/api/v1/recommendations/user/0"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").value("Validation failed"))
                .andExpect(jsonPath("$.errors.userId").exists());

        mockMvc.perform(get("/api/v1/recommendations/user/abc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").value(containsString("Invalid value 'abc'")));

        mockMvc.perform(post("/api/v1/recommendations/course-102/feedback")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"rating\":7}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.action").exists())
                .andExpect(jsonPath("$.errors.rating").exists());

        mockMvc.perform(post("/api/v1/recommendations/course-102/feedback")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"action\":\"UNKNOWN_ACTION\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(containsString("Malformed request body")));

        mockMvc.perform(post("/api/v1/recommendations/events/activity-completed")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.userId").exists());
    }

    @Test
    void allowsCorsPreflightFromLocalFrontendOrigins() throws Exception {
        mockMvc.perform(options("/api/v1/recommendations/user/42/generate")
                        .header(HttpHeaders.ORIGIN, "http://localhost:5173")
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "POST")
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_HEADERS, "Authorization, Content-Type"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, "http://localhost:5173"))
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_CREDENTIALS, "true"))
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_METHODS, containsString("POST")));
    }
}
