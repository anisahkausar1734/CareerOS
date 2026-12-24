package com.careeros.careeros_backend.controller;

import com.careeros.careeros_backend.security.OwnershipGuard;
import com.careeros.careeros_backend.security.AccountAccess;
import com.careeros.careeros_backend.security.OwnerScope;
import com.careeros.careeros_backend.dto.*;
import com.careeros.careeros_backend.service.InterviewService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
@RequestMapping("/api/interview")
@RequiredArgsConstructor
public class InterviewController {
    private final OwnershipGuard ownershipGuard;

    private final InterviewService interviewService;

    @PostMapping("/start")
    public StartInterviewResponse startInterview(
            @RequestBody
            StartInterviewRequest request
    ) {
        request.setEmail(AccountAccess.ownOrReject(request.getEmail()));
        return interviewService
                .startInterview(request);
    }

    @PostMapping("/answer")
    public InterviewTurnResponse submitAnswer(
            @RequestBody
            SubmitAnswerRequest request
    ) {
        ownershipGuard.interview(request.getSessionId());
        return interviewService
                .submitAnswer(request);
    }

    @PostMapping("/end")
public InterviewReportResponse endInterview(
        @RequestBody
        EndInterviewRequest request
) {
        ownershipGuard.interview(request.getSessionId());

    return interviewService.generateReport(
            request.getSessionId()
    );
}
@GetMapping("/history")
public List<InterviewHistoryResponse>
getInterviewHistory() {

    String email=AccountAccess.currentEmail();
    // New incarnations have no authorized retired email-only interview history.
    if(!OwnerScope.require(email).legacyUnboundAllowed())return List.of();
    return interviewService.getInterviewHistory(email);
}

}