package com.careeros.careeros_backend.controller;

import com.careeros.careeros_backend.security.AccountAccess;
import com.careeros.careeros_backend.service.GuidedPlanData;
import com.careeros.careeros_backend.service.GuidedPlanService;
import lombok.RequiredArgsConstructor;
import java.util.List;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;

@RestController @RequestMapping("/api/copilot/plans") @RequiredArgsConstructor
public class GuidedPlanController {
    private final GuidedPlanService service;
    @GetMapping public ResponseEntity<List<GuidedPlanService.View>> listOwn(){return response(service.list(AccountAccess.currentEmail()));}
    @PostMapping public ResponseEntity<GuidedPlanService.View> createOwn(@RequestBody GuidedPlanData.CreateRequest input){return response(service.create(AccountAccess.currentEmail(),input));}
    @PutMapping("/{id}") public ResponseEntity<GuidedPlanService.View> editOwn(@PathVariable String id,@RequestBody GuidedPlanData.EditRequest input){return response(service.edit(AccountAccess.currentEmail(),id,input));}
    @DeleteMapping("/{id}") public ResponseEntity<Void> deleteOwn(@PathVariable String id,@RequestParam Long expectedRevision){service.delete(AccountAccess.currentEmail(),id,expectedRevision);return ResponseEntity.noContent().cacheControl(CacheControl.noStore()).build();}
    private static <T>ResponseEntity<T> response(T body){return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(body);}
}
