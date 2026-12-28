package com.careeros.careeros_backend.controller;
import com.careeros.careeros_backend.security.AccountAccess;
import com.careeros.careeros_backend.service.*;
import lombok.RequiredArgsConstructor;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;

@RestController @RequestMapping("/api/professional-records/me") @RequiredArgsConstructor
public class ProfessionalRecordsController {
    private final ProfessionalRecordsService service;
    @GetMapping public ResponseEntity<ProfessionalRecordsData.View> getOwn(){return response(service.get(AccountAccess.currentEmail()));}
    @PutMapping public ResponseEntity<ProfessionalRecordsData.View> saveOwn(@RequestBody ProfessionalRecordsData.SaveRequest input){return response(service.save(AccountAccess.currentEmail(),input));}
    @DeleteMapping public ResponseEntity<ProfessionalRecordsData.View> deleteOwn(@RequestParam Long expectedRevision){return response(service.delete(AccountAccess.currentEmail(),expectedRevision));}
    private static <T>ResponseEntity<T> response(T body){return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(body);}
}
