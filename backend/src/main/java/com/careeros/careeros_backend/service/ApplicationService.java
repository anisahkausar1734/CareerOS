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
    private static final Set<String> STATUSES=Set.of("APPLIED","INTERVIEW","OFFER","REJECTED","SAVED","ACCEPTED","PENDING","WITHDRAWN");
    public Application addApplication(ApplicationRequest request){
        OwnerScope.Identity scope=OwnerScope.require(request.getEmail());
        Application a=Application.builder().email(scope.email()).ownerAccountId(scope.accountId()).savedDate(LocalDate.now()).build();
        apply(a,request);
        String source=PrivateRecordValidation.optional(request.getListingId(),250,"Listing ID");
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
        Application a=owned(scope,id);Application candidate=new Application();apply(candidate,request);
        // The original listing and ownership identity stay unchanged.
        if(candidate.getListingUrl()!=null&&list(scope).stream().anyMatch(other->!id.equals(other.getId())&&candidate.getListingUrl().equals(other.getListingUrl())))throw conflict();
        Update changes=new Update().set("company",candidate.getCompany()).set("role",candidate.getRole()).set("notes",candidate.getNotes())
                .set("listingUrl",candidate.getListingUrl()).set("status",candidate.getStatus()).set("applicationDate",candidate.getApplicationDate())
                .set("updatedDate",candidate.getUpdatedDate());
        return modify(scope,a,changes);
    }
    private static String digest(String accountId,String source){
        try{return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest((accountId.length()+":"+accountId+source).getBytes(StandardCharsets.UTF_8)));}catch(Exception impossible){throw new IllegalStateException(impossible);}
    }
    private static ResponseStatusException conflict(){return new ResponseStatusException(HttpStatus.CONFLICT,"Already saved in your application tracker");}
    private static void apply(Application a,ApplicationRequest r){
        String company=PrivateRecordValidation.required(r.getCompany(),150,"Company");
        String role=PrivateRecordValidation.required(r.getRole(),150,"Role");
        String notes=PrivateRecordValidation.optional(r.getNotes(),2000,"Notes");
        String link=PrivateRecordValidation.https(r.getListingUrl(),"Listing URL");
        String status=PrivateRecordValidation.status(r.getStatus(),STATUSES);
        LocalDate date=r.getApplicationDate();
        if(date!=null&&date.isAfter(LocalDate.now()))throw PrivateRecordValidation.bad("Application date cannot be in the future");
        a.setCompany(company);a.setRole(role);a.setNotes(notes);a.setListingUrl(link);a.setStatus(status);
        a.setApplicationDate(date);a.setUpdatedDate(LocalDate.now());
    }
    public List<Application> getApplications(String email){return list(OwnerScope.require(email));}
    private List<Application> list(OwnerScope.Identity scope){
        return applicationRepository.findAllOwned(scope.email(),ScopedPortfolioApplicationQueries.owners(scope)).stream()
                .filter(a->scope.email().equals(a.getEmail())&&scope.canAccess(a.getOwnerAccountId())).toList();
    }
    public void deleteApplication(String id){
        OwnerScope.Identity scope=OwnerScope.require(AccountAccess.currentEmail());Application a=owned(scope,id);
        if(mongo.remove(ScopedPortfolioApplicationQueries.selected(scope,id,a.getOwnerAccountId()),Application.class).getDeletedCount()!=1)throw missing();
    }
    public Application updateStatus(String id,String status){
        OwnerScope.Identity scope=OwnerScope.require(AccountAccess.currentEmail());Application a=owned(scope,id);
        return modify(scope,a,new Update().set("status",PrivateRecordValidation.status(status,STATUSES)).set("updatedDate",LocalDate.now()));
    }
    private Application modify(OwnerScope.Identity scope,Application a,Update changes){
        Application updated=mongo.findAndModify(ScopedPortfolioApplicationQueries.selected(scope,a.getId(),a.getOwnerAccountId()),changes,
                FindAndModifyOptions.options().returnNew(true).upsert(false),Application.class);
        if(updated==null||!a.getId().equals(updated.getId())||!scope.email().equals(updated.getEmail())||!Objects.equals(a.getOwnerAccountId(),updated.getOwnerAccountId()))throw missing();
        return updated;
    }
    private Application owned(OwnerScope.Identity scope,String id){
        return applicationRepository.findOwnedById(scope.email(),id,ScopedPortfolioApplicationQueries.owners(scope))
                .filter(a->id.equals(a.getId())&&scope.email().equals(a.getEmail())&&scope.canAccess(a.getOwnerAccountId())).orElseThrow(ApplicationService::missing);
    }
    private static ResponseStatusException missing(){return new ResponseStatusException(HttpStatus.NOT_FOUND,"Application not found");}
}
