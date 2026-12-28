package com.careeros.careeros_backend.controller;

import com.careeros.careeros_backend.security.AccountAccess;
import com.careeros.careeros_backend.service.LocalResumeReviewService;
import com.careeros.careeros_backend.service.ResumePortfolioService;
import java.util.List;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartHttpServletRequest;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/resume-portfolio")
@RequiredArgsConstructor
public class ResumePortfolioController {
    private final ResumePortfolioService portfolio;
    @GetMapping
    public ResponseEntity<List<ResumePortfolioService.Metadata>> listOwn(){
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(portfolio.list(AccountAccess.currentEmail()));
    }
    @PostMapping(consumes=MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ResumePortfolioService.Metadata> createOwn(MultipartHttpServletRequest req){
        var files=req.getMultiFileMap(); var fields=req.getParameterMap();
        if(req.getQueryString()!=null||!files.keySet().equals(Set.of("file"))||files.get("file").size()!=1||
            !fields.keySet().equals(Set.of("label","operationId"))||fields.values().stream().anyMatch(values->values.length!=1))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Send one PDF, version label and operation identifier.");
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(portfolio.create(AccountAccess.currentEmail(),files.getFirst("file"),req.getParameter("label"),req.getParameter("operationId")));
    }
    @GetMapping("/{recordId}/review")
    public ResponseEntity<LocalResumeReviewService.Review> reviewOwn(@PathVariable String recordId,@RequestParam(name="targetRole",required=false) String role){
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(portfolio.review(AccountAccess.currentEmail(),recordId,role));
    }
    @GetMapping("/{recordId}/file")
    public ResponseEntity<byte[]> downloadOwn(@PathVariable String recordId){
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).header("Content-Disposition","attachment; filename=resume-version.pdf")
            .header("X-Content-Type-Options","nosniff").contentType(MediaType.APPLICATION_PDF).body(portfolio.download(AccountAccess.currentEmail(),recordId));
    }
    @DeleteMapping("/{recordId}")
    public ResponseEntity<Void> deleteOwn(@PathVariable String recordId){
        portfolio.delete(AccountAccess.currentEmail(),recordId);
        return ResponseEntity.noContent().cacheControl(CacheControl.noStore()).build();
    }
}
