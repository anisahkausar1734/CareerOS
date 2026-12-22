package com.careeros.careeros_backend.controller;

import com.careeros.careeros_backend.security.AccountAccess;
import com.careeros.careeros_backend.dto.LearningResourceResponse;
import com.careeros.careeros_backend.service.LearningResourceService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/resources")
@RequiredArgsConstructor
public class LearningResourceController {
    private final LearningResourceService service;
    @GetMapping("/me")
    public ResponseEntity<LearningResourceResponse> getOwnResources(){return privateReport(service.getResources(AccountAccess.currentEmail()));}
    @GetMapping("/{email}")
    public ResponseEntity<LearningResourceResponse> getResources(@PathVariable String email){return privateReport(service.getResources(AccountAccess.requireEmail(email)));}
    private static ResponseEntity<LearningResourceResponse> privateReport(LearningResourceResponse report){
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(report);
    }
}
