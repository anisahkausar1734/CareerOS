package com.careeros.careeros_backend.controller;

import com.careeros.careeros_backend.security.AccountAccess;
import com.careeros.careeros_backend.service.LocalResumeReviewService;
import com.careeros.careeros_backend.service.LocalResumeReviewService.Review;
import com.careeros.careeros_backend.skillgap.RoleSkillRubric;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/resume-analysis/me")
@RequiredArgsConstructor
public class LocalResumeReviewController {
    private final LocalResumeReviewService review;
    @GetMapping public ResponseEntity<Review> getOwnReview(@RequestParam(name="targetRole",required=false) String role){return privateReview(role);}
    @PostMapping public ResponseEntity<Review> reanalyzeOwnReview(@RequestParam(name="targetRole",required=false) String role){return privateReview(role);}
    private ResponseEntity<Review> privateReview(String role){
        String email=AccountAccess.currentEmail();
        if(role!=null){
            if(role.length()>80||role.codePoints().anyMatch(Character::isISOControl))throw invalidRole();
            role=role.isBlank()?"":RoleSkillRubric.resolve(role).orElseThrow(LocalResumeReviewController::invalidRole).label();
        }
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(role==null?review.review(email):review.reviewForRole(email,role));
    }
    private static ResponseStatusException invalidRole(){return new ResponseStatusException(HttpStatus.BAD_REQUEST,"Choose a supported review role, or general document review.");}
}
