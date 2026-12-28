package com.careeros.careeros_backend.controller;
import com.careeros.careeros_backend.security.AccountAccess;
import com.careeros.careeros_backend.service.LocalPortfolioService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import java.util.List;
@RestController
@RequestMapping("/api/portfolio/me")
@RequiredArgsConstructor
public class LocalPortfolioController {
    private final LocalPortfolioService service;
    @GetMapping public ResponseEntity<List<LocalPortfolioService.Entry>> listOwn(){return noStore(service.list(AccountAccess.currentEmail()));}
    @GetMapping("/{id}") public ResponseEntity<LocalPortfolioService.Entry> getOwn(@PathVariable String id){return noStore(service.get(AccountAccess.currentEmail(),id));}
    @PostMapping public ResponseEntity<LocalPortfolioService.Entry> createOwn(@RequestBody LocalPortfolioService.Request request){return noStore(service.create(AccountAccess.currentEmail(),request));}
    @PutMapping("/{id}") public ResponseEntity<LocalPortfolioService.Entry> editOwn(@PathVariable String id,@RequestBody LocalPortfolioService.Request request){return noStore(service.update(AccountAccess.currentEmail(),id,request));}
    @PutMapping("/{id}/improvements") public ResponseEntity<LocalPortfolioService.Entry> updateOwnProgress(@PathVariable String id,@RequestBody LocalPortfolioService.ProgressRequest request){return noStore(service.updateProgress(AccountAccess.currentEmail(),id,request));}
    @DeleteMapping("/{id}") public ResponseEntity<Void> deleteOwn(@PathVariable String id){service.delete(AccountAccess.currentEmail(),id);return ResponseEntity.noContent().build();}
    private static <T> ResponseEntity<T> noStore(T data){return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(data);}
}
