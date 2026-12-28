package com.careeros.careeros_backend.controller;
import com.careeros.careeros_backend.security.AccountAccess;
import com.careeros.careeros_backend.service.PublicRepositoryEvidenceService;
import com.careeros.careeros_backend.service.LocalPortfolioService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.*;
@RestController
@RequestMapping("/api/project-evidence")
@RequiredArgsConstructor
public class PublicRepositoryEvidenceController {
    private final PublicRepositoryEvidenceService service;
    private final LocalPortfolioService portfolio;
    @PostMapping("/analyze") public ResponseEntity<PublicRepositoryEvidenceService.Report> analyzePublic(@RequestBody PublicRepositoryEvidenceService.Request request){
        String email=AccountAccess.currentEmail();
        if(request!=null&&request.projectId()!=null)portfolio.authorizePublicReview(email,request.projectId(),request.repositoryUrl());
        var report=service.analyze(request);
        if(request!=null&&request.projectId()!=null)portfolio.savePublicReview(email,request.projectId(),report);
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(report);
    }
}
