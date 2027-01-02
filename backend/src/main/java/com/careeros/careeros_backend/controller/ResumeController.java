package com.careeros.careeros_backend.controller;

import com.careeros.careeros_backend.security.AccountAccess;
import com.careeros.careeros_backend.dto.ResumeResponse;
import com.careeros.careeros_backend.service.ResumeService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartHttpServletRequest;
import org.springframework.http.MediaType;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import java.util.Set;

@RestController
@RequestMapping("/api/resumes")
@RequiredArgsConstructor
public class ResumeController {

    private final ResumeService resumeService;

    @PostMapping(value="/upload",consumes=MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResumeResponse uploadResume(MultipartHttpServletRequest req) {
        var files=req.getMultiFileMap();var fields=req.getParameterMap();
        if(req.getQueryString()!=null||!files.keySet().equals(Set.of("file"))||files.get("file").size()!=1||
            !fields.containsKey("email")||!Set.of("email","initialOnly","expectedUploadedAt").containsAll(fields.keySet())||
            fields.values().stream().anyMatch(values->values.length!=1))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Send one PDF, account email and optional initial upload flag.");
        String email=AccountAccess.requireEmail(req.getParameter("email")), initialOnly=req.getParameter("initialOnly");
        if(initialOnly!=null&&!Set.of("true","false").contains(initialOnly))throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Choose a valid primary upload option.");
        String expected=req.getParameter("expectedUploadedAt");
        if(expected!=null){
            if(!"false".equals(initialOnly))throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Confirm an explicit current Resume replacement.");
            return resumeService.uploadResume(email,files.getFirst("file"),false,expected);
        }
        return resumeService.uploadResume(email,files.getFirst("file"),"true".equals(initialOnly));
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
        @PathVariable String email, @RequestParam(name="expectedUploadedAt",required=false) String expectedUploadedAt
) {
        email = AccountAccess.requireEmail(email);
    if(expectedUploadedAt==null)resumeService.deleteResume(email);else resumeService.deleteResume(email,expectedUploadedAt);
}

}