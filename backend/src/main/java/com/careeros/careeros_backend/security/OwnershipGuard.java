package com.careeros.careeros_backend.security;

import com.careeros.careeros_backend.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class OwnershipGuard {
    private final ApplicationRepository applications;
    private final ProjectRepository projects;
    private final InterviewSessionRepository interviews;
    private final ResumeRefinementRepository refinements;
    public void application(String id) { AccountAccess.requireOwnedRecord(applications.findById(id).map(a -> a.getEmail()).orElse(null)); }
    public void project(String id) { AccountAccess.requireOwnedRecord(projects.findById(id).map(p -> p.getEmail()).orElse(null)); }
    public void interview(String id) { AccountAccess.requireOwnedRecord(interviews.findById(id).map(i -> i.getEmail()).orElse(null)); }
    public void refinement(String id) { AccountAccess.requireOwnedRecord(refinements.findById(id).map(r -> r.getEmail()).orElse(null)); }
}
