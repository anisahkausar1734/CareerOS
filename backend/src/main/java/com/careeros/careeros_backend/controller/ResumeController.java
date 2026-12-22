package com.careeros.careeros_backend.controller;

import com.careeros.careeros_backend.security.AccountAccess;
import com.careeros.careeros_backend.dto.ResumeResponse;
import com.careeros.careeros_backend.service.ResumeService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/resumes")
@RequiredArgsConstructor
public class ResumeController {

    private final ResumeService resumeService;

    @PostMapping("/upload")
    public ResumeResponse uploadResume(
            @RequestParam String email,
            @RequestParam MultipartFile file
    ) {
        email = AccountAccess.requireEmail(email);
        return resumeService.uploadResume(email, file);
    }

    @GetMapping("/file")
    public org.springframework.http.ResponseEntity<byte[]> downloadOwnResume() {
        return org.springframework.http.ResponseEntity.ok()
            .header("Content-Disposition", "attachment; filename=resume.pdf")
            .header("X-Content-Type-Options", "nosniff")
            .cacheControl(org.springframework.http.CacheControl.noStore())
            .contentType(org.springframework.http.MediaType.APPLICATION_PDF)
            .body(resumeService.download(AccountAccess.currentEmail()));
    }

    @GetMapping("/{email}")
    public ResumeResponse getResume(
            @PathVariable String email
    ) {
        email = AccountAccess.requireEmail(email);
        return resumeService.getResume(email);
    }

    @DeleteMapping("/{email}")
public void deleteResume(
        @PathVariable String email
) {
        email = AccountAccess.requireEmail(email);
    resumeService.deleteResume(email);
}

}