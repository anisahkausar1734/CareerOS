package com.careeros.careeros_backend.controller;

import com.careeros.careeros_backend.security.AccountAccess;
import com.careeros.careeros_backend.dto.SkillGapResponse;
import com.careeros.careeros_backend.service.LocalSkillGapService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/career/skill-gap")
@RequiredArgsConstructor
public class SkillGapController {
    private final LocalSkillGapService skillGapService;
    @GetMapping("/me") public ResponseEntity<SkillGapResponse> getOwnSkillGap() { return privateReport(skillGapService.get(AccountAccess.currentEmail())); }
    @PostMapping("/me") public ResponseEntity<SkillGapResponse> saveOwnSkillGap() { return privateReport(skillGapService.save(AccountAccess.currentEmail())); }
    /** Older frontend links may still include email; never allow cross-account reads. */
    @GetMapping("/{email}") public ResponseEntity<SkillGapResponse> getSkillGap(@PathVariable String email) { return privateReport(skillGapService.get(AccountAccess.requireEmail(email))); }
    private static ResponseEntity<SkillGapResponse> privateReport(SkillGapResponse report) {return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(report);}
}
