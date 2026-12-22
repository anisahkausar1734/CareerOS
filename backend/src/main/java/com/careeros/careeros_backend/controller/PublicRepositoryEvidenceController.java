package com.careeros.careeros_backend.controller;
import com.careeros.careeros_backend.security.AccountAccess;
import com.careeros.careeros_backend.service.PublicRepositoryEvidenceService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.*;
@RestController
@RequestMapping("/api/project-evidence")
@RequiredArgsConstructor
public class PublicRepositoryEvidenceController {
    private final PublicRepositoryEvidenceService service;
    @PostMapping("/analyze") public ResponseEntity<PublicRepositoryEvidenceService.Report> analyzePublic(@RequestBody PublicRepositoryEvidenceService.Request request){
        AccountAccess.currentEmail();
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(service.analyze(request));
    }
}
