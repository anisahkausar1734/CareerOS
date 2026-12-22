package com.careeros.careeros_backend.controller;

import com.careeros.careeros_backend.security.AccountAccess;
import com.careeros.careeros_backend.service.LocalRoadmapService;
import com.careeros.careeros_backend.service.LocalRoadmapService.Plan;
import com.careeros.careeros_backend.service.LocalRoadmapService.ProgressRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/roadmap/me")
@RequiredArgsConstructor
public class LocalRoadmapController {
    private final LocalRoadmapService roadmaps;
    @GetMapping public ResponseEntity<Plan> getOwnRoadmap(){return privatePlan(roadmaps.get(AccountAccess.currentEmail()));}
    @PostMapping("/progress") public ResponseEntity<Plan> updateOwnProgress(@RequestBody ProgressRequest request){return privatePlan(roadmaps.update(AccountAccess.currentEmail(),request));}
    private static ResponseEntity<Plan> privatePlan(Plan plan){return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(plan);}
}
