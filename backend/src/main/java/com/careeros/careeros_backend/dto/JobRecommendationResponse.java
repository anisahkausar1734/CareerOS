package com.careeros.careeros_backend.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class JobRecommendationResponse {

    private String targetRole;

    private List<JobListing> jobs;
    private Boolean cacheHit;
    private String fetchedAt;
    private String expiresAt;
    private String personalization;
    private String source;
}