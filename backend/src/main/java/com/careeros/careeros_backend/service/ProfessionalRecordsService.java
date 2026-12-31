package com.careeros.careeros_backend.service;

import com.careeros.careeros_backend.model.ProfessionalRecordsRecord;
import com.careeros.careeros_backend.repository.UserRepository;
import com.careeros.careeros_backend.security.OwnerScope;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.mongodb.core.*;
import org.springframework.data.mongodb.core.query.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import static com.careeros.careeros_backend.service.ProfessionalRecordsData.*;

/** Exact owner-only student-confirmed local professional records; no AI/provider request,
 * no automatic profile changes. Never delete the revision fence separately. */
@Service @RequiredArgsConstructor
public class ProfessionalRecordsService {
    private static final long MAX_REVISION=1_000_000_000L;
    private final CentralAiPolicy policy;
    private final MongoTemplate mongo;
    private final UserRepository users;
    private void privateWorkspace(OwnerScope.Identity owner){if(!policy.privateWorkspaceRelease(owner.email()))throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,"Private professional records is only available in a reviewed private workspace.");}
    private static ResponseStatusException conflict(){return new ResponseStatusException(HttpStatus.CONFLICT,"Saved professional records changed. Refresh before editing.");}
    private void fresh(OwnerScope.Identity owner){if(users.findById(owner.accountId()).filter(owner::matches).isEmpty())throw new ResponseStatusException(HttpStatus.UNAUTHORIZED,"Verified account changed. Sign in again.");}
    private static void requireRevision(Long revision){if(revision==null||revision<0||revision>MAX_REVISION)throw invalid();}
    private static String id(OwnerScope.Identity owner){return "professional-records:"+owner.accountId();}
    private static Query scope(OwnerScope.Identity owner){return Query.query(Criteria.where("_id").is(id(owner)).and("email").is(owner.email()).and("ownerAccountId").is(owner.accountId()));}
    private static Query cas(OwnerScope.Identity owner,ProfessionalRecordsRecord row){return scope(owner).addCriteria(Criteria.where("revision").is(row.getRevision()));}
    private static ProfessionalRecordsRecord checked(OwnerScope.Identity owner,ProfessionalRecordsRecord row){
        try{
            if(row==null||!id(owner).equals(row.getId())||!owner.email().equals(row.getEmail())||!owner.accountId().equals(row.getOwnerAccountId())||row.getRevision()==null||row.getRevision()<1||row.getRevision()>MAX_REVISION||
                !entries(row.getEntries()).equals(row.getEntries()))throw unavailable();
            return row;
        }catch(RuntimeException malformed){throw unavailable();}
    }
    private ProfessionalRecordsRecord load(OwnerScope.Identity owner){var row=mongo.findOne(scope(owner),ProfessionalRecordsRecord.class);return row==null?null:checked(owner,row);}
    private static View view(ProfessionalRecordsRecord row){return row==null?new View(0,List.of()):new View(row.getRevision(),List.copyOf(row.getEntries()));}
    private View replace(OwnerScope.Identity owner,ProfessionalRecordsRecord row,List<Entry> entries){
        if(row.getRevision()>=MAX_REVISION)throw conflict();
        long revision=row.getRevision()+1;
        var updated=mongo.findAndModify(cas(owner,row),new Update().set("entries",entries).set("revision",revision),FindAndModifyOptions.options().returnNew(true).upsert(false),ProfessionalRecordsRecord.class);
        if(updated==null)throw conflict();checked(owner,updated);
        if(updated.getRevision()!=revision||!updated.getEntries().equals(entries))throw unavailable();
        return view(updated);
    }
    public View get(String email){var owner=OwnerScope.require(email);privateWorkspace(owner);return view(load(owner));}
    public View save(String email,SaveRequest request){
        var owner=OwnerScope.require(email);privateWorkspace(owner);if(request==null)throw invalid();requireRevision(request.expectedRevision());
        var entries=entries(request.entries());fresh(owner);var row=load(owner);
        if(row==null){
            if(request.expectedRevision()!=0)throw conflict();
            var candidate=ProfessionalRecordsRecord.builder().id(id(owner)).email(owner.email()).ownerAccountId(owner.accountId()).revision(1L).entries(entries).build();
            try{var inserted=checked(owner,mongo.insert(candidate));if(inserted.getRevision()!=1||!inserted.getEntries().equals(entries))throw unavailable();return view(inserted);}
            catch(DuplicateKeyException concurrent){throw conflict();}
        }
        if(!row.getRevision().equals(request.expectedRevision()))throw conflict();
        if(row.getEntries().equals(entries))return view(row);
        return replace(owner,row,entries);
    }
    public View delete(String email,Long expectedRevision){
        var owner=OwnerScope.require(email);privateWorkspace(owner);requireRevision(expectedRevision);fresh(owner);var row=load(owner);
        if(row==null){if(expectedRevision!=0)throw conflict();return view(null);}
        if(!row.getRevision().equals(expectedRevision))throw conflict();
        // Drop ALL private content but retain the same owner-scoped fence and
        // monotonic revision, so any stale pre-delete PUT is rejected.
        return replace(owner,row,List.of());
    }
}
