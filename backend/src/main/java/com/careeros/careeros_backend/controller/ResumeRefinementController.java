package com.careeros.careeros_backend.controller;

import com.careeros.careeros_backend.security.OwnershipGuard;
import com.careeros.careeros_backend.security.AccountAccess;
import com.careeros.careeros_backend.security.OwnerScope;
import com.careeros.careeros_backend.dto.ResumeRefinementRequestDTO;
import com.careeros.careeros_backend.dto.ResumeRefinementResponseDTO;
import com.careeros.careeros_backend.service.ResumeRefinementService;

import lombok.RequiredArgsConstructor;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping(
        "/api/resume-refinement"
)
@RequiredArgsConstructor
public class ResumeRefinementController {
    private final OwnershipGuard ownershipGuard;

    private final ResumeRefinementService
            resumeRefinementService;

    @PostMapping("/generate")
    public ResponseEntity<
            ResumeRefinementResponseDTO
            > generateResume(
            @RequestBody
            ResumeRefinementRequestDTO request
    ) {
        request.setEmail(AccountAccess.ownOrReject(request.getEmail()));

        return ResponseEntity.ok(
                resumeRefinementService
                        .refineResume(
                                request
                        )
        );
    }

    @GetMapping("/history/{email}")
public ResponseEntity<?>
getHistory(
        @PathVariable
        String email
) {
        email = AccountAccess.requireEmail(email);
        // Retired email-only histories have not been migrated. New incarnations
        // must not inherit an old account's documents. No historical writer is released.
        if(!OwnerScope.require(email).legacyUnboundAllowed())return ResponseEntity.ok(java.util.List.of());

    return ResponseEntity.ok(
            resumeRefinementService
                    .getHistory(
                            email
                    )
    );
}

@GetMapping("/history/version/{id}")
public ResponseEntity<?>
getVersion(
        @PathVariable
        String id
) {
        if(!OwnerScope.require(AccountAccess.currentEmail()).legacyUnboundAllowed())
            return ResponseEntity.notFound().build();
        ownershipGuard.refinement(id);

    return ResponseEntity.ok(
            resumeRefinementService
                    .getVersion(
                            id
                    )
    );
}

}