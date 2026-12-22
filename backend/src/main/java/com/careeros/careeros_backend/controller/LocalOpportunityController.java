package com.careeros.careeros_backend.controller;
import com.careeros.careeros_backend.security.AccountAccess;
import com.careeros.careeros_backend.service.LocalOpportunityService;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
@RestController
@RequestMapping("/api/opportunities")
public class LocalOpportunityController {
    private final LocalOpportunityService service;
    public LocalOpportunityController(LocalOpportunityService service){this.service=service;}
    @GetMapping("/context")
    public ResponseEntity<LocalOpportunityService.Context> context() {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(service.context(AccountAccess.currentEmail()));
    }
}
