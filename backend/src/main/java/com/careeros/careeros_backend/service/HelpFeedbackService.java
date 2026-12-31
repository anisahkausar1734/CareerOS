package com.careeros.careeros_backend.service;

import com.careeros.careeros_backend.model.HelpFeedbackRecord;
import com.careeros.careeros_backend.repository.UserRepository;
import com.careeros.careeros_backend.security.OwnerScope;
import java.time.Instant;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.mongodb.core.*;
import org.springframework.data.mongodb.core.query.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import static com.careeros.careeros_backend.service.HelpFeedbackData.*;

@Service @RequiredArgsConstructor
public class HelpFeedbackService {
    private static final long MAX_REVISION=1_000_000_000L;
    private final CentralAiPolicy policy;
    private final MongoTemplate mongo;
    private final UserRepository users;
    private void privateWorkspace(OwnerScope.Identity owner){if(!policy.privateWorkspaceRelease(owner.email()))throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,"Private unsent help log is only available in a reviewed private workspace.");}
    private static ResponseStatusException conflict(){return new ResponseStatusException(HttpStatus.CONFLICT,"Saved help log changed or limit reached. Refresh before editing.");}
    private static ResponseStatusException missing(){return new ResponseStatusException(HttpStatus.NOT_FOUND,"Help log entry unavailable.");}
    private void fresh(OwnerScope.Identity owner){if(users.findById(owner.accountId()).filter(owner::matches).isEmpty())throw new ResponseStatusException(HttpStatus.UNAUTHORIZED,"Verified account changed. Sign in again.");}
    private static void revision(Long value){if(value==null||value<0||value>MAX_REVISION)throw invalid();}
    private static String key(OwnerScope.Identity owner){return "help-feedback:"+owner.accountId();}
    private static Query scope(OwnerScope.Identity owner){return Query.query(Criteria.where("_id").is(key(owner)).and("email").is(owner.email()).and("ownerAccountId").is(owner.accountId()));}
    private static View view(OwnerScope.Identity owner,HelpFeedbackRecord row){
        if(row==null)return new View(0,List.of());
        if(!key(owner).equals(row.getId())||!owner.email().equals(row.getEmail())||!owner.accountId().equals(row.getOwnerAccountId())||row.getRevision()==null||row.getRevision()<1||row.getRevision()>MAX_REVISION)throw unavailable();
        return new View(row.getRevision(),decode(row.getEntriesJson()));
    }
    private HelpFeedbackRecord load(OwnerScope.Identity owner){return mongo.findOne(scope(owner),HelpFeedbackRecord.class);}
    private View replace(OwnerScope.Identity owner,View old,List<Entry> entries){
        if(old.revision()>=MAX_REVISION)throw conflict();
        String json=encode(entries);long next=old.revision()+1;
        HelpFeedbackRecord updated;
        if(old.revision()==0){
            try{updated=mongo.insert(HelpFeedbackRecord.builder().id(key(owner)).email(owner.email()).ownerAccountId(owner.accountId()).revision(next).entriesJson(json).build());}
            catch(DuplicateKeyException duplicate){throw conflict();}
        }else{
            updated=mongo.findAndModify(scope(owner).addCriteria(Criteria.where("revision").is(old.revision())), new Update().set("entriesJson",json).set("revision",next),FindAndModifyOptions.options().returnNew(true).upsert(false),HelpFeedbackRecord.class);
            if(updated==null)throw conflict();
        }
        View result=view(owner,updated);
        if(result.revision()!=next||!result.entries().equals(entries))throw unavailable();
        return result;
    }
    public View get(String email){var owner=OwnerScope.require(email);privateWorkspace(owner);return view(owner,load(owner));}
    public View create(String email,CreateRequest request){
        var owner=OwnerScope.require(email);privateWorkspace(owner);if(request==null)throw invalid();revision(request.expectedRevision());var candidate=newEntry(request,Instant.now().toString());fresh(owner);
        View old=view(owner,load(owner));
        for(Entry entry:old.entries())if(entry.id().equals(candidate.id())){if(sameInput(entry,candidate))return old;throw conflict();}
        if(old.revision()!=request.expectedRevision()||old.entries().size()>=MAX_ENTRIES)throw conflict();
        List<Entry> next=new ArrayList<>(old.entries());next.add(0,candidate);return replace(owner,old,next);
    }
    public View edit(String email,String entryId,EditRequest request){
        var owner=OwnerScope.require(email);privateWorkspace(owner);id(entryId);if(request==null)throw invalid();revision(request.expectedRevision());String follow=plain(request.followUp(),500,true,false);
        if(request.closed()==null&&follow.isEmpty())throw invalid();fresh(owner);View old=view(owner,load(owner));if(old.revision()!=request.expectedRevision())throw conflict();
        List<Entry> next=new ArrayList<>(old.entries());
        for(int i=0;i<next.size();i++){Entry e=next.get(i);if(!e.id().equals(entryId))continue;
            String status=request.closed()==null?e.status():request.closed()?"CLOSED":"OPEN";
            if(follow.isEmpty()&&status.equals(e.status()))return old;
            Instant previous=Instant.parse(e.updatedAt()),now=Instant.now();String at=(now.isBefore(previous)?previous:now).toString();
            var notes=new ArrayList<>(e.followUps());if(!follow.isEmpty()){if(notes.size()>=MAX_FOLLOWUPS)throw conflict();notes.add(new FollowUp(follow,at));}
            next.set(i,new Entry(e.id(),e.category(),e.feature(),e.title(),e.description(),e.steps(),e.expectedBehavior(),e.actualBehavior(),e.frequency(),e.rating(),e.feedbackReason(),e.technicalMetadata(),status,e.createdAt(),at,List.copyOf(notes)));
            return replace(owner,old,next);
        }
        throw missing();
    }
    public View delete(String email,String entryId,Long expectedRevision){
        var owner=OwnerScope.require(email);privateWorkspace(owner);id(entryId);revision(expectedRevision);fresh(owner);View old=view(owner,load(owner));if(old.revision()!=expectedRevision)throw conflict();
        var next=old.entries().stream().filter(e->!e.id().equals(entryId)).toList();if(next.size()==old.entries().size())throw missing();return replace(owner,old,next);
    }
}
