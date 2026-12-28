package com.careeros.careeros_backend.controller;
import com.careeros.careeros_backend.security.AccountAccess;
import com.careeros.careeros_backend.service.*;
import lombok.RequiredArgsConstructor;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;

@RestController @RequestMapping("/api/career-explorer/saved") @RequiredArgsConstructor
public class CareerExplorerSavedController {
    private final CareerExplorerSavedService service;
    @GetMapping public ResponseEntity<CareerExplorerData.View> getOwn(){return response(service.get(AccountAccess.currentEmail()));}
    @PutMapping public ResponseEntity<CareerExplorerData.View> saveOwn(@RequestBody CareerExplorerData.SaveRequest input){return response(service.save(AccountAccess.currentEmail(),input));}
    @DeleteMapping public ResponseEntity<CareerExplorerData.View> deleteOwn(@RequestParam Long expectedRevision){return response(service.delete(AccountAccess.currentEmail(),expectedRevision));}
    private static <T>ResponseEntity<T> response(T body){return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(body);}
}
