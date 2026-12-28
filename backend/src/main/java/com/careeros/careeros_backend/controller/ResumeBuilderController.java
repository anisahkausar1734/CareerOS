package com.careeros.careeros_backend.controller;

import com.careeros.careeros_backend.security.AccountAccess;
import com.careeros.careeros_backend.service.ResumeBuilderDraft;
import com.careeros.careeros_backend.service.ResumeBuilderService;
import jakarta.servlet.http.HttpServletRequest;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/resume-builder/draft")
@RequiredArgsConstructor
public class ResumeBuilderController {
    private final ResumeBuilderService builder;
    @GetMapping public ResponseEntity<ResumeBuilderDraft.Envelope> getOwn(HttpServletRequest req){
        if(req.getQueryString()!=null)throw invalid();
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(builder.get(AccountAccess.currentEmail()));
    }
    @PutMapping(consumes=MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ResumeBuilderDraft.Envelope> saveOwn(@RequestBody ResumeBuilderDraft.SaveRequest input,HttpServletRequest req){
        if(req.getQueryString()!=null)throw invalid();
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(builder.save(AccountAccess.currentEmail(),input));
    }
    @DeleteMapping public ResponseEntity<Void> deleteOwn(HttpServletRequest req){
        var params=req.getParameterMap();
        if(!params.keySet().equals(Set.of("draftId","revision"))||params.values().stream().anyMatch(v->v.length!=1))throw invalid();
        String revision=req.getParameter("revision");
        if(revision==null||!revision.matches("[1-9][0-9]{0,9}"))throw invalid();
        builder.delete(AccountAccess.currentEmail(),req.getParameter("draftId"),Long.valueOf(revision));
        return ResponseEntity.noContent().cacheControl(CacheControl.noStore()).build();
    }
    private static ResponseStatusException invalid(){return new ResponseStatusException(HttpStatus.BAD_REQUEST,"Invalid private resume draft request.");}
}
