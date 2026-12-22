package com.careeros.careeros_backend.controller;

import com.careeros.careeros_backend.security.AccountAccess;
import com.careeros.careeros_backend.dto.CareerProgressResponse;
import com.careeros.careeros_backend.service.CareerProgressService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/progress")
@RequiredArgsConstructor
public class CareerProgressController {

    private final CareerProgressService
            careerProgressService;

    @GetMapping("/{email}")
    public CareerProgressResponse
    getProgress(
            @PathVariable String email
    ) {
        email = AccountAccess.requireEmail(email);

        return careerProgressService
                .getProgress(email);
    }
}
