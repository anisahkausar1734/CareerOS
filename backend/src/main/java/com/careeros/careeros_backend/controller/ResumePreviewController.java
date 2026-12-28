package com.careeros.careeros_backend.controller;

import com.careeros.careeros_backend.security.AccountAccess;
import com.careeros.careeros_backend.service.ResumePreviewService;
import com.careeros.careeros_backend.service.ResumeEditableSource;
import com.careeros.careeros_backend.service.ResumeService;
import com.careeros.careeros_backend.service.ResumePortfolioService;
import jakarta.servlet.http.HttpServletRequest;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartHttpServletRequest;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/resume-analysis/preview")
@RequiredArgsConstructor
public class ResumePreviewController {
    private final ResumePreviewService previews;
    private final ResumeService resumes;
    private final ResumePortfolioService portfolio;
    @PostMapping(value="/editable",consumes=MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ResumeEditableSource.Result> editableUpload(MultipartHttpServletRequest req){
        com.careeros.careeros_backend.security.OwnerScope.require(AccountAccess.currentEmail());
        var files=req.getMultiFileMap();
        if(req.getQueryString()!=null||!files.keySet().equals(Set.of("file"))||files.get("file").size()!=1||!req.getParameterMap().isEmpty())
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Send one authorized PDF only.");
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(ResumeEditableSource.upload(files.getFirst("file")));
    }
    @PostMapping("/editable-saved")
    public ResponseEntity<ResumeEditableSource.Result> editableSaved(HttpServletRequest req){
        var fields=req.getParameterMap();
        if(!fields.keySet().equals(Set.of("recordId","revision"))||fields.values().stream().anyMatch(v->v.length!=1)||req.getContentLengthLong()>0)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Select one exact saved Resume revision.");
        String email=AccountAccess.currentEmail(),id=req.getParameter("recordId"),revision=req.getParameter("revision");
        var result="primary".equals(id)?resumes.editable(email,revision):portfolio.editable(email,id,revision);
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(result);
    }
    @PostMapping(consumes=MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ResumePreviewService.Preview> preview(MultipartHttpServletRequest req){
        var files=req.getMultiFileMap();
        var fields=req.getParameterMap();
        if(!files.keySet().equals(Set.of("file"))||files.get("file").size()!=1||
                !Set.of("targetRole","academicStage","checkProfileName").containsAll(fields.keySet())||
                fields.values().stream().anyMatch(values->values.length!=1))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Send one PDF and valid temporary review options.");
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(previews.preview(AccountAccess.currentEmail(),files.getFirst("file"),
            req.getParameter("targetRole"),req.getParameter("academicStage"),req.getParameter("checkProfileName")));
    }
}
