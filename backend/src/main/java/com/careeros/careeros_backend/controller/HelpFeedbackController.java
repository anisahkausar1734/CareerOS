package com.careeros.careeros_backend.controller;
import com.careeros.careeros_backend.security.AccountAccess;
import com.careeros.careeros_backend.service.*;
import lombok.RequiredArgsConstructor;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;

@RestController @RequestMapping("/api/help-feedback/me") @RequiredArgsConstructor
public class HelpFeedbackController {
    private final HelpFeedbackService service;
    @GetMapping public ResponseEntity<HelpFeedbackData.View> getOwn(){return response(service.get(AccountAccess.currentEmail()));}
    @PostMapping public ResponseEntity<HelpFeedbackData.View> createOwn(@RequestBody HelpFeedbackData.CreateRequest request){return response(service.create(AccountAccess.currentEmail(),request));}
    @PutMapping("/{id}") public ResponseEntity<HelpFeedbackData.View> editOwn(@PathVariable String id,@RequestBody HelpFeedbackData.EditRequest request){return response(service.edit(AccountAccess.currentEmail(),id,request));}
    @DeleteMapping("/{id}") public ResponseEntity<HelpFeedbackData.View> deleteOwn(@PathVariable String id,@RequestParam Long expectedRevision){return response(service.delete(AccountAccess.currentEmail(),id,expectedRevision));}
    private static <T> ResponseEntity<T> response(T body){return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(body);}
}
