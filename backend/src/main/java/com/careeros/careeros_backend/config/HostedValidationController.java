package com.careeros.careeros_backend.config;

import org.springframework.core.env.Environment;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import java.time.Instant;

@RestController
@RequestMapping("/api/hosted-validation")
public class HostedValidationController {
    private final HostedValidationPolicy validation;
    public HostedValidationController(Environment env){validation=HostedValidationPolicy.from(env);}
    public record Capabilities(String mode,String provider,Instant expiresAt,String account){}
    @GetMapping("/capabilities") public ResponseEntity<Capabilities> capabilities(@RequestHeader(value=HostedValidationPolicy.HEADER,required=false) String access){
        if(!validation.accepts(access))throw new ResponseStatusException(HttpStatus.FORBIDDEN,"Temporary validation unavailable");
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(new Capabilities(validation.mode(),validation.provider(),validation.expiresAt(),validation.account()));
    }
}
