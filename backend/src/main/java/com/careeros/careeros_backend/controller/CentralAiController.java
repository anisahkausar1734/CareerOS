package com.careeros.careeros_backend.controller;
import com.careeros.careeros_backend.security.AccountAccess;
import com.careeros.careeros_backend.service.*;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;

@RestController @RequestMapping("/api/ai/copilot") @RequiredArgsConstructor
public class CentralAiController {
    private final CentralAiService service;
    private final AiThreadService threads;
    @GetMapping("/status") public ResponseEntity<CentralAiService.Status> status(){return response(service.status());}
    @PostMapping("/preview") public ResponseEntity<CentralAiService.Preview> preview(@RequestBody AiCopilotProtocol.PreviewRequest input){return response(service.preview(AccountAccess.currentEmail(),input));}
    @PostMapping("/generate") public ResponseEntity<CentralAiService.View> generate(@RequestBody AiCopilotProtocol.GenerateRequest input){return response(service.generate(AccountAccess.currentEmail(),input));}
    @GetMapping("/results") public ResponseEntity<List<CentralAiService.View>> results(){return response(service.list(AccountAccess.currentEmail()));}
    @DeleteMapping("/results/{id}") public ResponseEntity<Void> delete(@PathVariable String id,@RequestParam Long expectedRevision){service.delete(AccountAccess.currentEmail(),id,expectedRevision);return ResponseEntity.noContent().cacheControl(CacheControl.noStore()).build();}
    @GetMapping("/threads") public ResponseEntity<List<AiThreadService.View>> listThreads(){return response(threads.list(AccountAccess.currentEmail()));}
    @PostMapping("/threads") public ResponseEntity<AiThreadService.View> createThread(@RequestBody AiThreadService.CreateRequest input){return response(threads.create(AccountAccess.currentEmail(),input));}
    @PutMapping("/threads/{id}") public ResponseEntity<AiThreadService.View> editThread(@PathVariable String id,@RequestBody AiThreadService.EditRequest input){return response(threads.edit(AccountAccess.currentEmail(),id,input));}
    @DeleteMapping("/threads/{id}") public ResponseEntity<Void> deleteThread(@PathVariable String id,@RequestParam Long expectedRevision){threads.delete(AccountAccess.currentEmail(),id,expectedRevision);return ResponseEntity.noContent().cacheControl(CacheControl.noStore()).build();}
    private static <T>ResponseEntity<T> response(T body){return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(body);}
}
