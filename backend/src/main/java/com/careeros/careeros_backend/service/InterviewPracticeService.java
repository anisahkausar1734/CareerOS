package com.careeros.careeros_backend.service;

import com.careeros.careeros_backend.model.InterviewPracticeRecord;
import com.careeros.careeros_backend.model.Resume;
import com.careeros.careeros_backend.repository.ResumeRepository;
import com.careeros.careeros_backend.repository.UserRepository;
import com.careeros.careeros_backend.security.OwnerScope;
import java.time.*;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.query.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import static com.careeros.careeros_backend.service.InterviewPracticeState.*;

/** Local exact-owner practice sessions. A fixed slot cap and revision-bound
 * writes prevent unbounded records and stale overwrite, not distributed erasure. */
@Service @RequiredArgsConstructor
public class InterviewPracticeService {
    private static final int MAX_SESSIONS=12;
    private static final long MAX_REVISION=1_000_000_000L;
    private static final Object[] LOCKS=new Object[64];
    static{Arrays.setAll(LOCKS,i->new Object());}
    private final MongoTemplate mongo;
    private final UserRepository users;
    private final InterviewPracticeBank bank;
    private final ApplicationService applications;
    private final LocalPortfolioService projects;
    private final ResumeRepository resumes;
    private final ResumePortfolioService portfolio;
    public record SessionView(String id,long revision,String mode,String status,Context context,String bankVersion,Instant createdAt,Instant updatedAt,Instant completedAt,
        List<String> questionIds,int currentIndex,List<InterviewPracticeBank.SessionQuestion> questions,List<Response> responses,Summary summary,boolean canContinue){
        @Override public String toString(){return "PrivatePracticeView[redacted]";}
    }
    public record History(String id,long revision,String mode,String status,Context context,String bankVersion,Instant createdAt,Instant updatedAt,Instant completedAt,
        List<String> questionIds,int currentIndex,Summary summary,boolean canContinue){
        @Override public String toString(){return "PrivatePracticeHistory[redacted]";}
    }
    public InterviewPracticeBank.PublicCatalog bank(){return bank.publicCatalog();}
    private static Object lock(OwnerScope.Identity owner){return LOCKS[Math.floorMod(owner.accountId().hashCode(),LOCKS.length)];}
    private static String slot(OwnerScope.Identity owner,int n){return "practice:"+owner.accountId()+":"+n;}
    private static Criteria scope(OwnerScope.Identity owner){return Criteria.where("email").is(owner.email()).and("ownerAccountId").is(owner.accountId());}
    private static Query specific(OwnerScope.Identity owner,String id){return Query.query(scope(owner).and("sessionId").is(id));}
    private static Query cas(OwnerScope.Identity owner,InterviewPracticeRecord row,long revision){
        return Query.query(scope(owner).and("_id").is(row.getId()).and("sessionId").is(row.getSessionId()).and("revision").is(revision));
    }
    private static boolean validRevision(Long r){return r!=null&&r>=1&&r<=MAX_REVISION;}
    private static boolean owned(OwnerScope.Identity owner,InterviewPracticeRecord row){
        if(row==null||!owner.email().equals(row.getEmail())||!owner.accountId().equals(row.getOwnerAccountId()))return false;
        for(int i=1;i<=MAX_SESSIONS;i++)if(slot(owner,i).equals(row.getId()))return true;
        return false;
    }
    private void fresh(OwnerScope.Identity owner){
        if(users.findById(owner.accountId()).filter(owner::matches).isEmpty())throw new ResponseStatusException(HttpStatus.UNAUTHORIZED,"Verified account changed. Sign in again.");
    }
    private InterviewPracticeRecord find(OwnerScope.Identity owner,String id){
        if(!validUuid(id))throw invalid();
        InterviewPracticeRecord row=mongo.findOne(specific(owner,id),InterviewPracticeRecord.class);
        if(!owned(owner,row)||!id.equals(row.getSessionId()))throw new ResponseStatusException(HttpStatus.NOT_FOUND,"Private practice session not found.");
        validated(owner,row);return row;
    }
    private static Data validated(OwnerScope.Identity owner,InterviewPracticeRecord row){
        if(!owned(owner,row)||!validUuid(row.getSessionId())||!validRevision(row.getRevision())||row.getCreatedAt()==null||row.getUpdatedAt()==null)throw conflict();
        Data data=decode(row.getSessionJson());
        if("COMPLETED".equals(data.status())!=(row.getCompletedAt()!=null))throw conflict();
        return data;
    }
    private boolean available(Data d){return bank.version().equals(d.bankVersion())&&d.questionIds().stream().allMatch(id->bank.question(id)!=null);}
    private SessionView view(OwnerScope.Identity owner,InterviewPracticeRecord row){
        Data d=validated(owner,row);boolean available=available(d),reveal=reveal(d);
        List<InterviewPracticeBank.SessionQuestion> questions=new ArrayList<>();
        if(available)for(int i=0;i<d.questionIds().size();i++){
            var q=bank.question(d.questionIds().get(i));var r=d.responses().get(i);
            questions.add(InterviewPracticeBank.sessionQuestion(q,reveal,reveal&&("ANSWERED".equals(r.state())||"COMPLETED".equals(d.status()))));
        }
        return new SessionView(row.getSessionId(),row.getRevision(),d.mode(),d.status(),d.context(),d.bankVersion(),row.getCreatedAt(),row.getUpdatedAt(),row.getCompletedAt(),d.questionIds(),d.currentIndex(),List.copyOf(questions),visibleResponses(d),summary(d),available&&"IN_PROGRESS".equals(d.status()));
    }
    private History history(OwnerScope.Identity owner,InterviewPracticeRecord row){
        Data d=validated(owner,row);
        return new History(row.getSessionId(),row.getRevision(),d.mode(),d.status(),d.context(),d.bankVersion(),row.getCreatedAt(),row.getUpdatedAt(),row.getCompletedAt(),d.questionIds(),d.currentIndex(),summary(d),available(d)&&"IN_PROGRESS".equals(d.status()));
    }
    public List<History> list(String email){
        var owner=OwnerScope.require(email);var rows=mongo.find(Query.query(scope(owner)).with(Sort.by(Sort.Direction.DESC,"updatedAt")).limit(MAX_SESSIONS+1),InterviewPracticeRecord.class);
        if(rows.size()>MAX_SESSIONS||rows.stream().map(InterviewPracticeRecord::getSessionId).distinct().count()!=rows.size())throw conflict();
        return rows.stream().map(row->history(owner,row)).toList();
    }
    public SessionView get(String email,String id){var owner=OwnerScope.require(email);return view(owner,find(owner,id));}
    private void verifyContext(OwnerScope.Identity owner,Context c){
        if(c.applicationId()!=null){
            var app=applications.owned(owner,c.applicationId());
            if(c.roundId()!=null&&(app.getRounds()==null||app.getRounds().stream().noneMatch(r->r!=null&&c.roundId().equals(r.id()))))throw invalid();
        }
        if(c.projectId()!=null)projects.get(owner.email(),c.projectId());
        if("PRIMARY".equals(c.resumeSource())){
            var row=OwnedStudentRecords.resume(resumes,owner.email()).filter(r->r.getPdfBytes()!=null&&r.getPdfBytes().length>0&&r.getPdfBytes().length<=ResumeService.MAX_BYTES).orElseThrow(InterviewPracticeState::invalid);
            if(row.getUploadedAt()==null||!row.getUploadedAt().equals(LocalDateTime.parse(c.resumeUploadedAt())))throw invalid();
        }else if("PORTFOLIO".equals(c.resumeSource())){
            if(portfolio.list(owner.email()).stream().noneMatch(r->!r.refined()&&c.resumeRecordId().equals(r.recordId())&&r.uploadedAt()!=null&&r.uploadedAt().equals(LocalDateTime.parse(c.resumeUploadedAt()))))throw invalid();
        }
    }
    private SessionView retry(OwnerScope.Identity owner,StartRequest request,Data initial){
        InterviewPracticeRecord row=mongo.findOne(specific(owner,request.operationId()),InterviewPracticeRecord.class);
        if(row==null)return null;
        Data saved=validated(owner,row);
        if(!request.operationId().equals(row.getSessionId())||!saved.mode().equals(initial.mode())||!saved.bankVersion().equals(initial.bankVersion())||!saved.context().equals(initial.context())||!saved.questionIds().equals(initial.questionIds()))throw conflict();
        return view(owner,row);
    }
    public SessionView start(String email,StartRequest request){
        var owner=OwnerScope.require(email);
        if(request==null||!validUuid(request.operationId()))throw invalid();
        var initial=initial(bank.version(),request.mode(),normalize(request.context()),bank.checkedIds(request.bankVersion(),request.questionIds()));
        String json=encode(initial);
        synchronized(lock(owner)){
            fresh(owner);SessionView prior=retry(owner,request,initial);if(prior!=null)return prior;
            verifyContext(owner,initial.context());
            for(int n=1;n<=MAX_SESSIONS;n++){
                Instant now=Instant.now();
                var row=InterviewPracticeRecord.builder().id(slot(owner,n)).email(owner.email()).ownerAccountId(owner.accountId()).sessionId(request.operationId())
                    .revision(1L).createdAt(now).updatedAt(now).sessionJson(json).build();
                try{return view(owner,mongo.insert(row));}
                catch(DuplicateKeyException occupied){prior=retry(owner,request,initial);if(prior!=null)return prior;fresh(owner);}
            }
            throw new ResponseStatusException(HttpStatus.CONFLICT,"12 private practice sessions are already retained. Delete one explicitly to start another.");
        }
    }
    public SessionView change(String email,String id,Mutation request){
        var owner=OwnerScope.require(email);
        if(request==null||!validRevision(request.expectedRevision()))throw invalid();
        synchronized(lock(owner)){
            fresh(owner);var row=find(owner,id);
            if(!request.expectedRevision().equals(row.getRevision())||row.getRevision()>=MAX_REVISION)throw conflict();
            Data data=validated(owner,row),changed=apply(data,request,bank);
            String json=encode(changed);Instant now=Instant.now();
            Update update=new Update().set("sessionJson",json).set("updatedAt",now).set("revision",row.getRevision()+1);
            if("IN_PROGRESS".equals(data.status())&&"COMPLETED".equals(changed.status()))update.set("completedAt",now);
            long expected=row.getRevision();
            var result=mongo.findAndModify(cas(owner,row,expected),update,FindAndModifyOptions.options().returnNew(true).upsert(false),InterviewPracticeRecord.class);
            if(!owned(owner,result)||!id.equals(result.getSessionId())||!Long.valueOf(expected+1).equals(result.getRevision()))throw conflict();
            return view(owner,result);
        }
    }
    public void delete(String email,String id,Long expectedRevision){
        var owner=OwnerScope.require(email);if(!validRevision(expectedRevision))throw invalid();
        synchronized(lock(owner)){
            fresh(owner);var row=find(owner,id);if(!expectedRevision.equals(row.getRevision()))throw conflict();
            var result=mongo.remove(cas(owner,row,expectedRevision),InterviewPracticeRecord.class);
            if(!result.wasAcknowledged()||result.getDeletedCount()!=1)throw conflict();
        }
    }
}
