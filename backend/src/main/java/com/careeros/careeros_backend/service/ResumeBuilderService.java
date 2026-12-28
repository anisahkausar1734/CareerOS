package com.careeros.careeros_backend.service;

import com.careeros.careeros_backend.model.ResumeBuilderDraftRecord;
import com.careeros.careeros_backend.repository.UserRepository;
import com.careeros.careeros_backend.security.OwnerScope;
import java.time.Instant;
import java.util.UUID;
import java.util.regex.Pattern;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.query.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

/** Owner-only CAS. No upsert, no owner supplied by client, no legacy-unbound
 * adoption. UUID incarnation prevents stale edits after delete/recreate. */
@Service
@RequiredArgsConstructor
public class ResumeBuilderService {
    private static final Pattern UUID4=Pattern.compile("[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}");
    private static final long MAX_REVISION=1_000_000_000L;
    private final MongoTemplate mongo;
    private final UserRepository users;
    private static Criteria exactOwner(OwnerScope.Identity owner){
        // Prefix avoids conversion of 24-hex user IDs to ObjectId for this slot.
        return Criteria.where("_id").is("builder:"+owner.accountId()).and("email").is(owner.email()).and("ownerAccountId").is(owner.accountId());
    }
    private static Query specific(OwnerScope.Identity owner,String id,long revision){
        return Query.query(exactOwner(owner).and("draftId").is(id).and("revision").is(revision));
    }
    private static boolean validId(String id){return id!=null&&UUID4.matcher(id).matches();}
    private static boolean validRevision(Long revision){return revision!=null&&revision>=1&&revision<=MAX_REVISION;}
    private static boolean owned(OwnerScope.Identity owner,ResumeBuilderDraftRecord row){
        return row!=null&&("builder:"+owner.accountId()).equals(row.getId())&&owner.email().equals(row.getEmail())&&owner.accountId().equals(row.getOwnerAccountId());
    }
    private void fresh(OwnerScope.Identity owner){
        if(users.findById(owner.accountId()).filter(owner::matches).isEmpty())throw new ResponseStatusException(HttpStatus.UNAUTHORIZED,"Verified account changed. Sign in again.");
    }
    public ResumeBuilderDraft.Envelope get(String email){
        var owner=OwnerScope.require(email);
        var row=mongo.findOne(Query.query(exactOwner(owner)),ResumeBuilderDraftRecord.class);
        if(row==null)return new ResumeBuilderDraft.Envelope(null,0,null,null);
        return envelope(owner,row);
    }
    public ResumeBuilderDraft.Envelope save(String email,ResumeBuilderDraft.SaveRequest request){
        var owner=OwnerScope.require(email);
        if(request==null||request.revision()==null)throw ResumeBuilderDraft.bad();
        String json=ResumeBuilderDraft.encode(request.draft());
        boolean create=request.draftId()==null&&request.revision()==0;
        if(!create&&(!validId(request.draftId())||!validRevision(request.revision())))throw ResumeBuilderDraft.bad();
        fresh(owner);
        if(create){
            var row=ResumeBuilderDraftRecord.builder().id("builder:"+owner.accountId()).email(owner.email()).ownerAccountId(owner.accountId())
                .draftId(UUID.randomUUID().toString()).revision(1L).draftJson(json).updatedAt(Instant.now()).build();
            try{return envelope(owner,mongo.insert(row));}
            catch(DuplicateKeyException existing){throw ResumeBuilderDraft.unavailable();}
        }
        if(request.revision()>=MAX_REVISION)throw ResumeBuilderDraft.unavailable();
        var updated=mongo.findAndModify(specific(owner,request.draftId(),request.revision()),
            new Update().set("draftJson",json).set("updatedAt",Instant.now()).inc("revision",1L),
            FindAndModifyOptions.options().returnNew(true),ResumeBuilderDraftRecord.class);
        if(updated==null||!request.draftId().equals(updated.getDraftId())||!Long.valueOf(request.revision()+1).equals(updated.getRevision()))throw ResumeBuilderDraft.unavailable();
        return envelope(owner,updated);
    }
    public void delete(String email,String id,Long revision){
        var owner=OwnerScope.require(email);
        if(!validId(id)||!validRevision(revision))throw ResumeBuilderDraft.bad();
        fresh(owner);
        var result=mongo.remove(specific(owner,id,revision),ResumeBuilderDraftRecord.class);
        if(!result.wasAcknowledged()||result.getDeletedCount()!=1)throw ResumeBuilderDraft.unavailable();
    }
    private static ResumeBuilderDraft.Envelope envelope(OwnerScope.Identity owner,ResumeBuilderDraftRecord row){
        if(!owned(owner,row)||!validId(row.getDraftId())||!validRevision(row.getRevision())||row.getUpdatedAt()==null)throw ResumeBuilderDraft.unavailable();
        return new ResumeBuilderDraft.Envelope(row.getDraftId(),row.getRevision(),ResumeBuilderDraft.decode(row.getDraftJson()),row.getUpdatedAt());
    }
}
