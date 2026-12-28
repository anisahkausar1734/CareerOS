package com.careeros.careeros_backend.controller;

import com.careeros.careeros_backend.security.OwnershipGuard;
import com.careeros.careeros_backend.security.AccountAccess;
import com.careeros.careeros_backend.dto.ApplicationRequest;
import com.careeros.careeros_backend.model.Application;
import com.careeros.careeros_backend.service.ApplicationService;

import lombok.RequiredArgsConstructor;

import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/applications")
@RequiredArgsConstructor
public class ApplicationController {
    private final OwnershipGuard ownershipGuard;

    private final ApplicationService applicationService;

    @PostMapping
    public Application addApplication(
            @RequestBody ApplicationRequest request
    ) {
        request.setEmail(AccountAccess.ownOrReject(request.getEmail()));

        return applicationService.visible(applicationService.addApplication(request));
    }

    @GetMapping("/{email}")
    public List<Application> getApplications(
            @PathVariable String email
    ) {
        email = AccountAccess.requireEmail(email);

        return applicationService.getApplications(email);
    }

    @PutMapping("/{id}")
    public Application updateStatus(
            @PathVariable String id,
            @RequestParam String status,
            @RequestParam(name="expectedRevision",required=false) Long expectedRevision
    ) {
        ownershipGuard.application(id);

        return applicationService.visible(applicationService.updateStatus(
                id,
                status,expectedRevision
        ));
    }

    @DeleteMapping("/{id}")
    public void deleteApplication(
            @PathVariable String id,
            @RequestParam(name="expectedRevision",required=false) Long expectedRevision
    ) {
        ownershipGuard.application(id);

        applicationService.deleteApplication(id,expectedRevision);
    }
    @GetMapping("/me")
    public org.springframework.http.ResponseEntity<List<Application>> listOwn(){
        return org.springframework.http.ResponseEntity.ok().cacheControl(org.springframework.http.CacheControl.noStore()).body(applicationService.getApplications(AccountAccess.currentEmail()));
    }

    @PutMapping("/{id}/details")
    public Application editOwn(@PathVariable String id,@RequestBody ApplicationRequest request){
        return applicationService.visible(applicationService.editApplication(AccountAccess.currentEmail(),id,request));
    }
}