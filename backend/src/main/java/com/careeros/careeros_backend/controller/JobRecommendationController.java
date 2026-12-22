package com.careeros.careeros_backend.controller;
import com.careeros.careeros_backend.security.AccountAccess;

import com.careeros.careeros_backend.dto.JobRecommendationResponse;
import com.careeros.careeros_backend.dto.JobSearchRequest;
import com.careeros.careeros_backend.service.LocalOpportunityService;
import org.springframework.http.*;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/jobs")
@RequiredArgsConstructor
public class JobRecommendationController {

    private final LocalOpportunityService opportunities;

    @PostMapping("/search")
    public ResponseEntity<JobRecommendationResponse> searchJobs(@RequestBody JobSearchRequest request) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(
            opportunities.search(AccountAccess.currentEmail(),request,false));
    }
}
