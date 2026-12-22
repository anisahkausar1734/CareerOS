package com.careeros.careeros_backend.controller;

import com.careeros.careeros_backend.security.AccountAccess;
import com.careeros.careeros_backend.dto.JobRecommendationResponse;
import com.careeros.careeros_backend.dto.JobSearchRequest;
import com.careeros.careeros_backend.service.LocalOpportunityService;
import org.springframework.http.*;

import lombok.RequiredArgsConstructor;

import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/internships")
@RequiredArgsConstructor
public class InternshipController {

    private final LocalOpportunityService opportunities;

    @PostMapping("/search")
    public ResponseEntity<JobRecommendationResponse> search(@RequestBody JobSearchRequest request) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(
            opportunities.search(AccountAccess.currentEmail(),request,true));
    }
    @GetMapping("/recommend/{email}")
    public ResponseEntity<Void> getRecommendations(@PathVariable String email) {
        AccountAccess.requireEmail(email);
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).build();
    }
}
