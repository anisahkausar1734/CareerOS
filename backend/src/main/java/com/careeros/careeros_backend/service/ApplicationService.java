package com.careeros.careeros_backend.service;
import com.careeros.careeros_backend.dto.ApplicationRequest;
import com.careeros.careeros_backend.model.Application;
import com.careeros.careeros_backend.security.AccountAccess;
import com.careeros.careeros_backend.security.OwnerScope;
import com.careeros.careeros_backend.security.ScopedPortfolioApplicationQueries;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.query.Update;
import com.careeros.careeros_backend.repository.ApplicationRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import java.time.LocalDate;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;
@Service
@RequiredArgsConstructor
public class ApplicationService {
    private final ApplicationRepository applicationRepository;
    private final MongoTemplate mongo;
    @org.springframework.beans.factory.annotation.Value("${careeros.hosted-pilot.enabled:false}")
    private boolean hostedPilot;
    private void requireRequirementsLocal(ApplicationRequest request){
        if(hostedPilot&&(request.has("requirements")||request.hasAdvancedDetails()))throw new ResponseStatusException(HttpStatus.FORBIDDEN,"Closed synthetic hosted pilot: private tracker details editing unavailable");
    }
    public Application addApplication(ApplicationRequest request){
        OwnerScope.Identity scope=OwnerScope.require(request.getEmail());
        requireRequirementsLocal(request);
        Application a=Application.builder().email(scope.email()).ownerAccountId(scope.accountId()).savedDate(LocalDate.now()).build();
        apply(a,request);
        ApplicationLifecycle.initialize(a,request);
        ApplicationAdvancedDetails.initialize(a,request);
        String source=PrivateRecordValidation.line(request.getListingId(),250,"Listing ID",false);
        a.setListingId(source);
        List<Application> own=list(scope);
        for(Application previous:own){
            boolean sameSource=source!=null&&source.equals(previous.getListingId());
            boolean sameLink=a.getListingUrl()!=null&&a.getListingUrl().equals(previous.getListingUrl());
            boolean sameManual=source==null&&a.getListingUrl()==null&&previous.getListingId()==null&&previous.getListingUrl()==null&&a.getCompany().equalsIgnoreCase(previous.getCompany())&&a.getRole().equalsIgnoreCase(previous.getRole());
            if(sameSource||sameLink||sameManual)throw conflict();
        }
        if(source==null)return applicationRepository.insert(a);
        // Same account/listing ID has one deterministic primary key, even across concurrent saves.
        a.setId("listing-"+digest(scope.accountId(),source));
        try{return applicationRepository.insert(a);}catch(DuplicateKeyException duplicate){throw conflict();}
    }
    public Application editApplication(String email,String id,ApplicationRequest request){
        OwnerScope.Identity scope=OwnerScope.require(email);
        Application a=owned(scope,id);
        requireRequirementsLocal(request);
        if(request.getEmail()!=null)AccountAccess.ownOrReject(request.getEmail());
        long revision=ApplicationLifecycle.expected(a,request.getExpectedRevision(),request.hasLifecycleFields());
        Application candidate=new Application();apply(candidate,request);
        // The original listing and ownership identity stay unchanged.
        if(list(scope).stream().anyMatch(other->!id.equals(other.getId())&&
            (candidate.getListingUrl()!=null&&candidate.getListingUrl().equals(other.getListingUrl())||
             a.getListingId()==null&&candidate.getListingUrl()==null&&other.getListingId()==null&&other.getListingUrl()==null&&
             candidate.getCompany().equalsIgnoreCase(other.getCompany())&&candidate.getRole().equalsIgnoreCase(other.getRole()))))throw conflict();
        Update changes=new Update().set("company",candidate.getCompany()).set("role",candidate.getRole()).set("notes",candidate.getNotes())
                .set("listingUrl",candidate.getListingUrl()).set("status",candidate.getStatus()).set("applicationDate",candidate.getApplicationDate())
                .set("updatedDate",candidate.getUpdatedDate());
        ApplicationLifecycle.applyLifecycle(request,changes);
        ApplicationAdvancedDetails.apply(a,request,changes);
        ApplicationLifecycle.recordTransition(a,candidate.getStatus(),changes);
        return modify(scope,a,revision,changes);
    }
    private static String digest(String accountId,String source){
        try{return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest((accountId.length()+":"+accountId+source).getBytes(StandardCharsets.UTF_8)));}catch(Exception impossible){throw new IllegalStateException(impossible);}
    }
    private static ResponseStatusException conflict(){return new ResponseStatusException(HttpStatus.CONFLICT,"Already saved in your application tracker");}
    private static void apply(Application a,ApplicationRequest r){
        String company=PrivateRecordValidation.line(r.getCompany(),150,"Company",true);
        String role=PrivateRecordValidation.line(r.getRole(),150,"Role",true);
        String notes=PrivateRecordValidation.optional(r.getNotes(),2000,"Notes");
        String link=PrivateRecordValidation.https(r.getListingUrl(),"Listing URL");
        String status=ApplicationLifecycle.status(r.getStatus());
        LocalDate date=r.getApplicationDate();
        if(date!=null&&(date.isBefore(LocalDate.of(1900,1,1))||date.isAfter(LocalDate.now(java.time.ZoneId.of("Asia/Kolkata")))))throw PrivateRecordValidation.bad("Application date must be from 1900 through today (India)");
        a.setCompany(company);a.setRole(role);a.setNotes(notes);a.setListingUrl(link);a.setStatus(status);
        a.setApplicationDate(date);a.setUpdatedDate(LocalDate.now());
    }
    public List<Application> getApplications(String email){return list(OwnerScope.require(email)).stream().map(this::visible).toList();}
    /** Hosted exposes only prior synthetic tracker fields even if a local-only
     * field were unexpectedly present in a record. Never mutate the stored row. */
    public Application visible(Application a){
        if(!hostedPilot)return a;
        return Application.builder().id(a.getId()).email(a.getEmail()).ownerAccountId(a.getOwnerAccountId())
            .company(a.getCompany()).role(a.getRole()).status(a.getStatus()).applicationDate(a.getApplicationDate()).notes(a.getNotes())
            .listingId(a.getListingId()).listingUrl(a.getListingUrl()).savedDate(a.getSavedDate()).updatedDate(a.getUpdatedDate())
            .opportunityType(a.getOpportunityType()).priority(a.getPriority()).deadline(a.getDeadline()).location(a.getLocation()).source(a.getSource())
            .archived(a.getArchived()).revision(a.getRevision()).statusHistory(a.getStatusHistory()).tasks(a.getTasks()).rounds(a.getRounds()).offer(a.getOffer())
            .tags(a.getTags()).pinned(a.getPinned()).reminderLeadDays(a.getReminderLeadDays()).build();
    }
    private List<Application> list(OwnerScope.Identity scope){
        return applicationRepository.findAllOwned(scope.email(),ScopedPortfolioApplicationQueries.owners(scope)).stream()
                .filter(a->scope.email().equals(a.getEmail())&&scope.canAccess(a.getOwnerAccountId())).toList();
    }
    public void deleteApplication(String id){deleteApplication(id,null);}
    public void deleteApplication(String id,Long expectedRevision){
        OwnerScope.Identity scope=OwnerScope.require(AccountAccess.currentEmail());Application a=owned(scope,id);
        long revision=ApplicationLifecycle.expected(a,expectedRevision,false);
        var result=mongo.remove(selectedRevision(scope,a,revision),Application.class);
        if(!result.wasAcknowledged()||result.getDeletedCount()!=1)throw ApplicationLifecycle.stale();
    }
    public Application updateStatus(String id,String status){return updateStatus(id,status,null);}
    public Application updateStatus(String id,String status,Long expectedRevision){
        OwnerScope.Identity scope=OwnerScope.require(AccountAccess.currentEmail());Application a=owned(scope,id);
        long revision=ApplicationLifecycle.expected(a,expectedRevision,false);
        String next=ApplicationLifecycle.status(status);
        Update changes=new Update().set("status",next).set("updatedDate",LocalDate.now());
        ApplicationLifecycle.recordTransition(a,next,changes);
        return modify(scope,a,revision,changes);
    }
    private static org.springframework.data.mongodb.core.query.Query selectedRevision(OwnerScope.Identity scope,Application a,long revision){
        return ScopedPortfolioApplicationQueries.selected(scope,a.getId(),a.getOwnerAccountId())
            .addCriteria(org.springframework.data.mongodb.core.query.Criteria.where("revision").is(revision==0?null:revision));
    }
    Application modify(OwnerScope.Identity scope,Application a,long revision,Update changes){
        if(revision>=ApplicationLifecycle.MAX_REVISION)throw ApplicationLifecycle.stale();
        changes.set("revision",revision+1);
        Application updated=mongo.findAndModify(selectedRevision(scope,a,revision),changes,
                FindAndModifyOptions.options().returnNew(true).upsert(false),Application.class);
        if(updated==null||!a.getId().equals(updated.getId())||!scope.email().equals(updated.getEmail())||!Objects.equals(a.getOwnerAccountId(),updated.getOwnerAccountId())
            ||!Long.valueOf(revision+1).equals(updated.getRevision()))throw ApplicationLifecycle.stale();
        return updated;
    }
    Application owned(OwnerScope.Identity scope,String id){
        PrivateRecordValidation.identifier(id);
        return applicationRepository.findOwnedById(scope.email(),id,ScopedPortfolioApplicationQueries.owners(scope))
                .filter(a->id.equals(a.getId())&&scope.email().equals(a.getEmail())&&scope.canAccess(a.getOwnerAccountId())).orElseThrow(ApplicationService::missing);
    }
    private static ResponseStatusException missing(){return new ResponseStatusException(HttpStatus.NOT_FOUND,"Application not found");}
}
