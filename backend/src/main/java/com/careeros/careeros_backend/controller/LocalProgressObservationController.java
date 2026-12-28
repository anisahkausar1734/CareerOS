package com.careeros.careeros_backend.controller;
import com.careeros.careeros_backend.security.AccountAccess;
import com.careeros.careeros_backend.service.*;
import lombok.RequiredArgsConstructor;
import java.util.List;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;

@RestController @RequestMapping("/api/career-progress") @RequiredArgsConstructor
public class LocalProgressObservationController {
    private final LocalProgressObservationService service;
    @GetMapping("/current") public ResponseEntity<CareerProgressMetrics.Observation> currentOwn(@RequestParam(defaultValue="GENERAL") String purpose){return response(service.current(AccountAccess.currentEmail(),purpose));}
    @GetMapping("/snapshots") public ResponseEntity<List<LocalProgressObservationService.View>> listOwn(){return response(service.list(AccountAccess.currentEmail()));}
    @PostMapping("/snapshots") public ResponseEntity<LocalProgressObservationService.View> createOwn(@RequestBody LocalProgressObservationService.CreateRequest input){return response(service.create(AccountAccess.currentEmail(),input));}
    @DeleteMapping("/snapshots/{id}") public ResponseEntity<Void> deleteOwn(@PathVariable String id,@RequestParam Long expectedRevision){service.delete(AccountAccess.currentEmail(),id,expectedRevision);return ResponseEntity.noContent().cacheControl(CacheControl.noStore()).build();}
    private static <T>ResponseEntity<T> response(T value){return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(value);}
}
