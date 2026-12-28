package com.careeros.careeros_backend.controller;
import com.careeros.careeros_backend.service.*;
import com.careeros.careeros_backend.security.AccountAccess;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;

@RestController @RequestMapping("/api/interview-practice") @RequiredArgsConstructor
public class InterviewPracticeController {
    private final InterviewPracticeService service;
    @GetMapping("/bank")
    public ResponseEntity<InterviewPracticeBank.PublicCatalog> bank(){return privateResponse(service.bank());}
    @PostMapping("/sessions")
    public ResponseEntity<InterviewPracticeService.SessionView> start(@RequestBody InterviewPracticeState.StartRequest request){return privateResponse(service.start(AccountAccess.currentEmail(),request));}
    @GetMapping("/sessions")
    public ResponseEntity<List<InterviewPracticeService.History>> list(){return privateResponse(service.list(AccountAccess.currentEmail()));}
    @GetMapping("/sessions/{id}")
    public ResponseEntity<InterviewPracticeService.SessionView> get(@PathVariable String id){return privateResponse(service.get(AccountAccess.currentEmail(),id));}
    @PutMapping("/sessions/{id}")
    public ResponseEntity<InterviewPracticeService.SessionView> change(@PathVariable String id,@RequestBody InterviewPracticeState.Mutation request){return privateResponse(service.change(AccountAccess.currentEmail(),id,request));}
    @DeleteMapping("/sessions/{id}")
    public ResponseEntity<Void> delete(@PathVariable String id,@RequestParam Long expectedRevision){service.delete(AccountAccess.currentEmail(),id,expectedRevision);return ResponseEntity.noContent().cacheControl(CacheControl.noStore()).build();}
    private static <T>ResponseEntity<T> privateResponse(T body){return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(body);}
}
