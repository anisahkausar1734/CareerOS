package com.careeros.careeros_backend.controller;
import com.careeros.careeros_backend.service.LocalCareerCopilotService;
import com.careeros.careeros_backend.security.AccountAccess;
import lombok.RequiredArgsConstructor;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
@RestController
@RequestMapping("/api/copilot/me")
@RequiredArgsConstructor
public class LocalCareerCopilotController {
    private final LocalCareerCopilotService service;
    @PostMapping public ResponseEntity<LocalCareerCopilotService.Answer> askOwn(@RequestBody LocalCareerCopilotService.Request request){
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(service.ask(AccountAccess.currentEmail(),request));
    }
}
