package com.careeros.careeros_backend.service;
import com.careeros.careeros_backend.dto.ApplicationRequest;
import com.careeros.careeros_backend.model.Application;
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
    private static final Set<String> STATUSES=Set.of("APPLIED","INTERVIEW","OFFER","REJECTED","SAVED","ACCEPTED","PENDING","WITHDRAWN");
    public Application addApplication(ApplicationRequest request){
        Application a=Application.builder().email(request.getEmail()).savedDate(LocalDate.now()).build();
        apply(a,request);
        String source=PrivateRecordValidation.optional(request.getListingId(),250,"Listing ID");
        a.setListingId(source);
        List<Application> own=applicationRepository.findByEmail(a.getEmail());
        for(Application previous:own){
            boolean sameSource=source!=null&&source.equals(previous.getListingId());
            boolean sameLink=a.getListingUrl()!=null&&a.getListingUrl().equals(previous.getListingUrl());
            boolean sameManual=source==null&&a.getListingUrl()==null&&previous.getListingId()==null&&previous.getListingUrl()==null&&a.getCompany().equalsIgnoreCase(previous.getCompany())&&a.getRole().equalsIgnoreCase(previous.getRole());
            if(sameSource||sameLink||sameManual)throw conflict();
        }
        if(source==null)return applicationRepository.save(a);
        // Same account/listing ID has one deterministic primary key, even across concurrent saves.
        a.setId("listing-"+digest(a.getEmail(),source));
        try{return applicationRepository.insert(a);}catch(DuplicateKeyException duplicate){throw conflict();}
    }
    public Application editApplication(String email,String id,ApplicationRequest request){
        Application a=owned(email,id);apply(a,request);
        // The original listing identity stays unchanged. Prevent accidental same-link duplicates.
        if(a.getListingUrl()!=null&&applicationRepository.findByEmail(email).stream().anyMatch(other->!id.equals(other.getId())&&a.getListingUrl().equals(other.getListingUrl())))throw conflict();
        return applicationRepository.save(a);
    }
    private static String digest(String email,String source){
        try{return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest((email.length()+":"+email+source).getBytes(StandardCharsets.UTF_8)));}catch(Exception impossible){throw new IllegalStateException(impossible);}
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
    public List<Application> getApplications(String email){return applicationRepository.findByEmail(email);}
    public void deleteApplication(String id){applicationRepository.deleteById(id);}
    public Application updateStatus(String id,String status){
        Application a=applicationRepository.findById(id).orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND,"Application not found"));
        a.setStatus(PrivateRecordValidation.status(status,STATUSES));a.setUpdatedDate(LocalDate.now());return applicationRepository.save(a);
    }
    private Application owned(String email,String id){return applicationRepository.findById(id).filter(a->email.equals(a.getEmail())).orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND,"Application not found"));}
}
