package com.careeros.careeros_backend.config;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import java.util.Map;
import java.util.Set;

/** Fail closed: reviewed local account/data flows are enabled; unreviewed external features are not. */
@Configuration
public class LocalApiReleaseGate implements WebMvcConfigurer {
    private static final Map<String, Set<String>> LOCAL = Map.ofEntries(
        Map.entry("HostedBetaController",Set.of("status","signup","withdraw")),
        Map.entry("HostedBetaProfileController",Set.of("getOwn","saveOwn","editOwn")),
        Map.entry("HostedValidationController",Set.of("capabilities")),
        Map.entry("PrivacyController", Set.of("exportOwn","eraseOwn")),
        Map.entry("AuthController", Set.of("test","csrf","signup","login","me","requestVerification","confirmVerification","requestReset","confirmReset","changePassword")),
        Map.entry("StudentProfileController", Set.of("saveProfile","getProfile","updateProfile")),
        Map.entry("UserProfileController", Set.of("getProfile")), // legacy full-record writes can overwrite credential versions,
        Map.entry("ApplicationResumeAssociationController", Set.of("getOwn","changeOwn","downloadOwn","editRequirements")),
        Map.entry("ApplicationController", Set.of("addApplication","getApplications","updateStatus","deleteApplication","listOwn","editOwn")),
        Map.entry("ResumeController", Set.of("uploadResume","downloadOwnResume","getResume","deleteResume")),
        Map.entry("ResumePortfolioController",Set.of("listOwn","createOwn","reviewOwn","downloadOwn","deleteOwn")),
        Map.entry("ResumeBuilderController",Set.of("getOwn","saveOwn","deleteOwn")),
        Map.entry("ProjectController", Set.of("getProjects","getProjectById","deleteProject")),
        Map.entry("LocalPortfolioController", Set.of("listOwn","getOwn","createOwn","editOwn","deleteOwn","updateOwnProgress")),
        Map.entry("CentralAiController",Set.of("status","preview","generate","results","delete","listThreads","createThread","editThread","deleteThread")),
        Map.entry("HelpFeedbackController",Set.of("getOwn","createOwn","editOwn","deleteOwn")),
        Map.entry("NotificationController",Set.of("getOwn","updateOwn")),
        Map.entry("ProfessionalRecordsController",Set.of("getOwn","saveOwn","deleteOwn")),
        Map.entry("CareerExplorerSavedController",Set.of("getOwn","saveOwn","deleteOwn")),
        Map.entry("LocalProgressObservationController",Set.of("currentOwn","listOwn","createOwn","deleteOwn")),
        Map.entry("GuidedPlanController",Set.of("listOwn","createOwn","editOwn","deleteOwn")),
        Map.entry("LocalCareerCopilotController", Set.of("askOwn")),
        Map.entry("LocalInternshipAnalysisController", Set.of("analyzeOwn")),
        Map.entry("PublicRepositoryEvidenceController", Set.of("analyzePublic")),
        Map.entry("ResumeRefinementController", Set.of("getHistory","getVersion")),
        Map.entry("LocalResumeReviewController", Set.of("getOwnReview","reanalyzeOwnReview")),
        Map.entry("ResumePreviewController", Set.of("preview","editableUpload","editableSaved")),
        Map.entry("InterviewPracticeController", Set.of("bank","start","list","get","change","delete")),
        Map.entry("InterviewController", Set.of("getInterviewHistory")),
        Map.entry("LearningResourceController", Set.of("getResources","getOwnResources")),
        Map.entry("SkillGapController", Set.of("getOwnSkillGap","saveOwnSkillGap","getSkillGap")),
        Map.entry("LocalRoadmapController", Set.of("getOwnRoadmap","updateOwnProgress")),
        // Only the reviewed manual searches; no profile-derived recommendations or AI match calls.
        // The provider itself defaults disabled until its free plan and key are configured.
        Map.entry("LocalOpportunityController", Set.of("context")),
        Map.entry("JobRecommendationController", Set.of("searchJobs")),
        Map.entry("InternshipController", Set.of("search"))
    );
    @Override public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(new HandlerInterceptor() {
            @Override public boolean preHandle(HttpServletRequest request,HttpServletResponse response,Object handler) {
                if (!(handler instanceof HandlerMethod method)) return true;
                String controller = method.getBeanType().getSimpleName();
                if (!LOCAL.getOrDefault(controller, Set.of()).contains(method.getMethod().getName()))
                    throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "This feature is disabled pending privacy and integration verification");
                return true;
            }
        }).addPathPatterns("/api/**");
    }
}
