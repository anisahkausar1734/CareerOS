package com.careeros.careeros_backend.controller;
import com.careeros.careeros_backend.model.Application;
import com.careeros.careeros_backend.security.AccountAccess;
import com.careeros.careeros_backend.service.ApplicationResumeAssociationService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;

@RestController @RequestMapping("/api/applications/{id}") @RequiredArgsConstructor
public class ApplicationResumeAssociationController {
    private final ApplicationResumeAssociationService service;
    @GetMapping("/resume-association")
    public ResponseEntity<ApplicationResumeAssociationService.State> getOwn(@PathVariable String id){
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(service.get(AccountAccess.currentEmail(),id));
    }
    @PutMapping("/resume-association")
    public ResponseEntity<Application> changeOwn(@PathVariable String id,@RequestBody ApplicationResumeAssociationService.Request request){
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(service.change(AccountAccess.currentEmail(),id,request));
    }
    @GetMapping("/resume-association/file")
    public ResponseEntity<byte[]> downloadOwn(@PathVariable String id,@RequestParam String slot,@RequestParam Long expectedRevision){
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).header("Content-Disposition","attachment; filename=application-resume.pdf")
            .header("X-Content-Type-Options","nosniff").contentType(MediaType.APPLICATION_PDF).body(service.download(AccountAccess.currentEmail(),id,slot,expectedRevision));
    }
    @PutMapping("/requirements")
    public ResponseEntity<Application> editRequirements(@PathVariable String id,@RequestBody ApplicationResumeAssociationService.RequirementsRequest request){
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(service.editRequirements(AccountAccess.currentEmail(),id,request));
    }
}
