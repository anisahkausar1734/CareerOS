package com.careeros.careeros_backend.controller;
import com.careeros.careeros_backend.security.AccountAccess;
import com.careeros.careeros_backend.service.LocalInternshipAnalysisService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
@RestController
@RequestMapping("/api/internship-analysis/me")
@RequiredArgsConstructor
public class LocalInternshipAnalysisController{
    private final LocalInternshipAnalysisService service;
    @PostMapping public ResponseEntity<LocalInternshipAnalysisService.Result> analyzeOwn(@RequestBody LocalInternshipAnalysisService.Request request){
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(service.analyze(AccountAccess.currentEmail(),request));
    }
}
