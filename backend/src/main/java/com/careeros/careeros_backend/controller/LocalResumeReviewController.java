package com.careeros.careeros_backend.controller;

import com.careeros.careeros_backend.security.AccountAccess;
import com.careeros.careeros_backend.service.LocalResumeReviewService;
import com.careeros.careeros_backend.service.LocalResumeReviewService.Review;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/resume-analysis/me")
@RequiredArgsConstructor
public class LocalResumeReviewController {
    private final LocalResumeReviewService review;
    @GetMapping public ResponseEntity<Review> getOwnReview(){return privateReview();}
    @PostMapping public ResponseEntity<Review> reanalyzeOwnReview(){return privateReview();}
    private ResponseEntity<Review> privateReview(){return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(review.review(AccountAccess.currentEmail()));}
}
