package com.careeros.careeros_backend.controller;
import com.careeros.careeros_backend.security.AccountAccess;
import com.careeros.careeros_backend.service.*;
import lombok.RequiredArgsConstructor;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
@RestController @RequestMapping("/api/notifications/me") @RequiredArgsConstructor
public class NotificationController {
    private final NotificationService service;
    @GetMapping public ResponseEntity<NotificationData.View> getOwn(){return response(service.get(AccountAccess.currentEmail()));}
    @PutMapping public ResponseEntity<NotificationData.View> updateOwn(@RequestBody NotificationData.Mutation input){return response(service.update(AccountAccess.currentEmail(),input));}
    private static <T>ResponseEntity<T> response(T body){return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(body);}
}
