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
    public void application(String id) {
        if(id==null||id.length()>128||!id.matches("[A-Za-z0-9._-]+")||id.equals(".")||id.equals(".."))AccountAccess.requireOwnedRecord(null);
        OwnerScope.Identity scope=OwnerScope.require(AccountAccess.currentEmail());
        if(applications.findOwnedById(scope.email(),id,ScopedPortfolioApplicationQueries.owners(scope))
                .filter(a->id.equals(a.getId())&&scope.email().equals(a.getEmail())&&scope.canAccess(a.getOwnerAccountId())).isEmpty())
            AccountAccess.requireOwnedRecord(null);
    }
    public void project(String id) {
        OwnerScope.Identity scope=OwnerScope.require(AccountAccess.currentEmail());
        if(projects.findOwnedById(scope.email(),id,ScopedPortfolioApplicationQueries.owners(scope))
                .filter(p->id.equals(p.getId())&&scope.email().equals(p.getEmail())&&scope.canAccess(p.getOwnerAccountId())).isEmpty())
            AccountAccess.requireOwnedRecord(null);
    }
    public void interview(String id) { AccountAccess.requireOwnedRecord(interviews.findById(id).map(i -> i.getEmail()).orElse(null)); }
    public void refinement(String id) { AccountAccess.requireOwnedRecord(refinements.findById(id).map(r -> r.getEmail()).orElse(null)); }
}
