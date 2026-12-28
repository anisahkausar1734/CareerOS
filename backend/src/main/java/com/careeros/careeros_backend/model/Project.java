package com.careeros.careeros_backend.model;

import lombok.*;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import com.careeros.careeros_backend.dto.github.RepositoryFingerprint;
import com.careeros.careeros_backend.dto.projectanalysis.ProjectCareerImpact;
import com.careeros.careeros_backend.dto.projectanalysis.ProjectEngineeringAnalysis;

import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Document(collection = "projects")
public class Project {
@Id

private String id;

private String email;

    @com.fasterxml.jackson.annotation.JsonIgnore
    @lombok.ToString.Exclude
    private String ownerAccountId;

private String projectName;

private String description;
// Bounded self-reported facts and checklist. No raw provider responses.
private String individualContribution;
private String achievements;
private List<String> completedImprovements;
private String reviewedRepositoryUrl;
private String publicReviewedAt;
private String publicPrimaryLanguage;
private String publicTreeStatus;
private List<String> publicStackSignals;
private List<String> publicObserved;
private List<String> publicMissing;
private List<String> publicUnassessed;
private String publicManifestStatus;
private List<String> publicManifestFiles;
private List<String> publicDependencySignals;
private List<String> publicFileIndicators;
private String publicSourceStatus;
private Integer publicSourceCandidates;
private Integer publicSourceImplementationCount;
private Integer publicSourceTestCount;
private List<String> publicSourceSampleKinds;
private List<String> publicSourceIndicators;
private com.careeros.careeros_backend.service.PublicRepositoryEvidenceService.ArchiveCoverage publicArchiveCoverage;
private PublicReviewSummary previousPublicReview;
public record PublicReviewSummary(String fetchedAt,String commitSha,List<String> indicators,Integer meaningfulImplementation,Integer meaningfulTests){}

private List<String> techStack;

private String githubUrl;

private String liveUrl;

private ProjectEngineeringAnalysis engineeringAnalysis;

private ProjectCareerImpact careerImpact;

private RepositoryFingerprint repositoryFingerprint;

private LocalDateTime analyzedAt;

private Integer analysisVersion;

private Integer repositoryQualityScore;

private LocalDateTime createdAt;

private String analysisStatus;
private String portfolioStatus;

private LocalDateTime updatedAt;

}