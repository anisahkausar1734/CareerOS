package com.careeros.careeros_backend.controller;

import com.careeros.careeros_backend.security.AccountAccess;
import com.careeros.careeros_backend.dto.CompanyReadinessResponse;
import com.careeros.careeros_backend.service.CompanyReadinessService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/career")
@RequiredArgsConstructor
public class CompanyReadinessController {

    private final CompanyReadinessService
            companyReadinessService;

    @GetMapping(
            "/company-readiness/{email}"
    )
    public CompanyReadinessResponse
    getReadiness(
            @PathVariable String email
    ) {
        email = AccountAccess.requireEmail(email);

        return companyReadinessService
                .getReadiness(email);
    }
}