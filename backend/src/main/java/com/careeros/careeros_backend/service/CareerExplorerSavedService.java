package com.careeros.careeros_backend.service;

import com.careeros.careeros_backend.model.CareerExplorerSavedRecord;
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
import static com.careeros.careeros_backend.service.CareerExplorerData.*;

/** Exact owner-only student-confirmed local exploration; no AI/provider request,
 * no automatic profile changes. Never delete the revision fence separately. */
@Service @RequiredArgsConstructor
public class CareerExplorerSavedService {
    private static final long MAX_REVISION=1_000_000_000L;
    private final CentralAiPolicy policy;
    private final MongoTemplate mongo;
    private final UserRepository users;
    private void privateWorkspace(OwnerScope.Identity owner){if(!policy.privateWorkspaceRelease(owner.email()))throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,"Private saved exploration is only available in a reviewed private workspace.");}
    private static ResponseStatusException conflict(){return new ResponseStatusException(HttpStatus.CONFLICT,"Saved career exploration changed. Refresh before editing.");}
    private void fresh(OwnerScope.Identity owner){if(users.findById(owner.accountId()).filter(owner::matches).isEmpty())throw new ResponseStatusException(HttpStatus.UNAUTHORIZED,"Verified account changed. Sign in again.");}
    private static void requireRevision(Long revision){if(revision==null||revision<0||revision>MAX_REVISION)throw invalid();}
    private static String id(OwnerScope.Identity owner){return "career-explorer:"+owner.accountId();}
    private static Query scope(OwnerScope.Identity owner){return Query.query(Criteria.where("_id").is(id(owner)).and("email").is(owner.email()).and("ownerAccountId").is(owner.accountId()));}
    private static Query cas(OwnerScope.Identity owner,CareerExplorerSavedRecord row){return scope(owner).addCriteria(Criteria.where("revision").is(row.getRevision()));}
    private static CareerExplorerSavedRecord checked(OwnerScope.Identity owner,CareerExplorerSavedRecord row){
        try{
            if(row==null||!id(owner).equals(row.getId())||!owner.email().equals(row.getEmail())||!owner.accountId().equals(row.getOwnerAccountId())||row.getRevision()==null||row.getRevision()<1||row.getRevision()>MAX_REVISION||
                !entries(row.getEntries()).equals(row.getEntries())||!preferences(row.getPreferences()).equals(row.getPreferences()))throw unavailable();
            return row;
        }catch(RuntimeException malformed){throw unavailable();}
    }
    private CareerExplorerSavedRecord load(OwnerScope.Identity owner){var row=mongo.findOne(scope(owner),CareerExplorerSavedRecord.class);return row==null?null:checked(owner,row);}
    private static View view(CareerExplorerSavedRecord row){return row==null?new View(0,List.of(),List.of()):new View(row.getRevision(),List.copyOf(row.getEntries()),List.copyOf(row.getPreferences()));}
    private View replace(OwnerScope.Identity owner,CareerExplorerSavedRecord row,List<Entry> entries,List<String> preferences){
        if(row.getRevision()>=MAX_REVISION)throw conflict();
        long revision=row.getRevision()+1;
        var updated=mongo.findAndModify(cas(owner,row),new Update().set("entries",entries).set("preferences",preferences).set("revision",revision),FindAndModifyOptions.options().returnNew(true).upsert(false),CareerExplorerSavedRecord.class);
        if(updated==null)throw conflict();checked(owner,updated);
        if(updated.getRevision()!=revision||!updated.getEntries().equals(entries)||!updated.getPreferences().equals(preferences))throw unavailable();
        return view(updated);
    }
    public View get(String email){var owner=OwnerScope.require(email);privateWorkspace(owner);return view(load(owner));}
    public View save(String email,SaveRequest request){
        var owner=OwnerScope.require(email);privateWorkspace(owner);if(request==null)throw invalid();requireRevision(request.expectedRevision());
        var entries=entries(request.entries());var preferences=preferences(request.preferences());fresh(owner);var row=load(owner);
        if(row==null){
            if(request.expectedRevision()!=0)throw conflict();
            var candidate=CareerExplorerSavedRecord.builder().id(id(owner)).email(owner.email()).ownerAccountId(owner.accountId()).revision(1L).entries(entries).preferences(preferences).build();
            try{var inserted=checked(owner,mongo.insert(candidate));if(inserted.getRevision()!=1||!inserted.getEntries().equals(entries)||!inserted.getPreferences().equals(preferences))throw unavailable();return view(inserted);}
            catch(DuplicateKeyException concurrent){throw conflict();}
        }
        if(!row.getRevision().equals(request.expectedRevision()))throw conflict();
        if(row.getEntries().equals(entries)&&row.getPreferences().equals(preferences))return view(row);
        return replace(owner,row,entries,preferences);
    }
    public View delete(String email,Long expectedRevision){
        var owner=OwnerScope.require(email);privateWorkspace(owner);requireRevision(expectedRevision);fresh(owner);var row=load(owner);
        if(row==null){if(expectedRevision!=0)throw conflict();return view(null);}
        if(!row.getRevision().equals(expectedRevision))throw conflict();
        // Drop ALL private content but retain the same owner-scoped fence and
        // monotonic revision, so any stale pre-delete PUT is rejected.
        return replace(owner,row,List.of(),List.of());
    }
}
