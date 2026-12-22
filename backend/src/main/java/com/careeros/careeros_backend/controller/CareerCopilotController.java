package com.careeros.careeros_backend.controller;

import com.careeros.careeros_backend.security.AccountAccess;
import com.careeros.careeros_backend.dto.CopilotRequest;
import com.careeros.careeros_backend.dto.CopilotResponse;
import com.careeros.careeros_backend.service.CareerCopilotService;

import lombok.RequiredArgsConstructor;

import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/copilot")
@RequiredArgsConstructor
public class CareerCopilotController {

    private final CareerCopilotService
            careerCopilotService;

    @PostMapping
    public CopilotResponse ask(
            @RequestBody CopilotRequest request
    ) {
        request.setEmail(AccountAccess.ownOrReject(request.getEmail()));

        return careerCopilotService.ask(
                request.getEmail(),
                request.getQuestion(),
                request.getHistory()
        );
    }
}