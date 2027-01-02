package com.careeros.careeros_backend.service;

import com.careeros.careeros_backend.model.Application;
import com.careeros.careeros_backend.model.Resume;
import com.careeros.careeros_backend.model.ResumePortfolioRecord;
import com.careeros.careeros_backend.repository.ResumeRepository;
import com.careeros.careeros_backend.security.OwnerScope;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.*;
import java.util.*;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.JsonNode;
import lombok.RequiredArgsConstructor;

/** Private, bounded references to actual saved bytes, not independent PDF copies.
 * A later deletion or replacement makes a historical reference unavailable.
 * No job submission, external request, identity inference or distributed fence. */
@Service @RequiredArgsConstructor
public class ApplicationResumeAssociationService {
    private final ApplicationService applications;
    private final ResumeRepository resumes;
    private final MongoTemplate mongo;
    private static final Set<String> ACTIONS=Set.of("SELECT","CLEAR_SELECTION","CONFIRM_SUBMITTED","REPLACE_SUBMITTED","CLEAR_SUBMITTED");
    public record Request(Long expectedRevision,String action,String sourceType,String recordId,String versionToken){
        @Override public String toString(){return "ResumeAssociationRequest[redacted]";}
    }
    public record RequirementsRequest(Long expectedRevision,String requirements){
        @Override public String toString(){return "PrivateRequirementsRequest[redacted]";}
    }
    public record Choice(String sourceType,String recordId,String fileName,LocalDateTime uploadedAt,String versionToken){
        @Override public String toString(){return "PrivateResumeChoice[redacted]";}
    }
    public record ReferenceView(String sourceType,String recordId,String fileName,LocalDateTime uploadedAt,Instant submittedConfirmedAt){}
    public record State(long revision,ReferenceView selected,ReferenceView submitted,boolean selectedAvailable,boolean submittedAvailable,List<Choice> choices){}
    private record Source(Choice choice,byte[] bytes){
        @Override public String toString(){return "PrivateResumeSource[redacted]";}
    }
    public static void validateRequest(JsonNode root,boolean requirements){
        if(root==null||!root.isObject())throw invalid();
        JsonNode rev=root.get("expectedRevision");
        if(rev==null||!rev.isIntegralNumber()||!rev.canConvertToLong())throw invalid();
        Set<String> keys=new HashSet<>();for(String key:root.propertyNames())keys.add(key);
        if(requirements){
            if(!keys.equals(Set.of("expectedRevision","requirements")))throw invalid();
            if(!root.get("requirements").isNull()&&!root.get("requirements").isTextual())throw invalid();
            return;
        }
        JsonNode action=root.get("action");
        if(action==null||!action.isTextual()||!ACTIONS.contains(action.asText()))throw invalid();
        if(!"SELECT".equals(action.asText())){
            if(!keys.equals(Set.of("expectedRevision","action")))throw invalid();
            return;
        }
        if(!keys.equals(Set.of("expectedRevision","action","sourceType","recordId","versionToken")))throw invalid();
        if(!root.get("sourceType").isTextual()||!root.get("versionToken").isTextual()||
                !(root.get("recordId").isNull()||root.get("recordId").isTextual()))throw invalid();
    }
    public State get(String email,String id){
        var owner=OwnerScope.require(email);
        synchronized(ResumeMutationLocks.lock(owner.accountId())){
            Application row=applications.owned(owner,id);
            List<Source> sources=sources(owner);
            return new State(ApplicationLifecycle.revision(row),view(row.getSelectedResume()),view(row.getSubmittedResume()),matching(sources,row.getSelectedResume())!=null,
                matching(sources,row.getSubmittedResume())!=null,sources.stream().map(Source::choice).toList());
        }
    }
    public Application change(String email,String id,Request req){
        var owner=OwnerScope.require(email);
        if(req==null||req.action()==null||!ACTIONS.contains(req.action()))throw invalid();
        synchronized(ResumeMutationLocks.lock(owner.accountId())){
            Application row=applications.owned(owner,id);
            long revision=ApplicationLifecycle.expected(row,req.expectedRevision(),true);
            if(!"SELECT".equals(req.action())&&(req.sourceType()!=null||req.recordId()!=null||req.versionToken()!=null))throw invalid();
            Update changes=new Update().set("updatedDate",LocalDate.now());
            switch(req.action()){
                case "SELECT" -> {
                    if(!validSource(req.sourceType(),req.recordId())||!validToken(req.versionToken()))throw invalid();
                    Source source=sources(owner).stream().filter(s->req.sourceType().equals(s.choice().sourceType())&&Objects.equals(req.recordId(),s.choice().recordId())&&req.versionToken().equals(s.choice().versionToken())).findFirst().orElseThrow(ApplicationResumeAssociationService::unavailable);
                    changes.set("selectedResume",reference(source.choice(),null));
                }
                case "CLEAR_SELECTION" -> changes.set("selectedResume",null);
                case "CLEAR_SUBMITTED" -> changes.set("submittedResume",null);
                case "CONFIRM_SUBMITTED","REPLACE_SUBMITTED" -> {
                    if(("CONFIRM_SUBMITTED".equals(req.action()))!=(row.getSubmittedResume()==null))
                        throw new ResponseStatusException(HttpStatus.CONFLICT,"Refresh and explicitly choose whether to replace the previously recorded submission.");
                    Source source=matching(sources(owner),row.getSelectedResume());
                    if(source==null)throw unavailable();
                    changes.set("submittedResume",reference(source.choice(),Instant.now()));
                }
                default -> throw invalid();
            }
            return applications.modify(owner,row,revision,changes);
        }
    }
    public Application editRequirements(String email,String id,RequirementsRequest request){
        var owner=OwnerScope.require(email);if(request==null)throw invalid();
        Application row=applications.owned(owner,id);
        long revision=ApplicationLifecycle.expected(row,request.expectedRevision(),true);
        return applications.modify(owner,row,revision,new Update().set("requirements",OpportunityManualInputQuality.requirements(request.requirements())).set("updatedDate",LocalDate.now()));
    }
    public byte[] download(String email,String id,String slot,Long expectedRevision){
        var owner=OwnerScope.require(email);
        if(!Set.of("SELECTED","SUBMITTED").contains(slot==null?"":slot))throw invalid();
        synchronized(ResumeMutationLocks.lock(owner.accountId())){
            Application row=applications.owned(owner,id);
            ApplicationLifecycle.expected(row,expectedRevision,true);
            Source source=matching(sources(owner),"SELECTED".equals(slot)?row.getSelectedResume():row.getSubmittedResume());
            if(source==null)throw unavailable();
            return source.bytes().clone();
        }
    }
    private List<Source> sources(OwnerScope.Identity owner){
        List<Source> result=new ArrayList<>();
        OwnedStudentRecords.resume(resumes,owner.email()).ifPresent(row->add(result,owner,"PRIMARY",null,row.getResumeFileName(),row.getUploadedAt(),row.getPdfBytes()));
        Query q=Query.query(Criteria.where("email").is(owner.email()).and("ownerAccountId").is(owner.accountId())).limit(ResumePortfolioService.MAX_ADDITIONAL+1);
        q.fields().include("email").include("ownerAccountId").include("recordId").include("fileName").include("uploadedAt").include("pdfBytes");
        var rows=mongo.find(q,ResumePortfolioRecord.class);
        if(rows.size()>ResumePortfolioService.MAX_ADDITIONAL)throw unavailable();
        Set<String> ids=new HashSet<>();
        for(var row:rows){
            if(!owner.email().equals(row.getEmail())||!owner.accountId().equals(row.getOwnerAccountId())||
                !validSource("PORTFOLIO",row.getRecordId())||!ids.add(row.getRecordId()))throw unavailable();
            add(result,owner,"PORTFOLIO",row.getRecordId(),row.getFileName(),row.getUploadedAt(),row.getPdfBytes());
        }
        return List.copyOf(result);
    }
    private static void add(List<Source> result,OwnerScope.Identity owner,String type,String id,String name,LocalDateTime time,byte[] bytes){
        if(time==null||bytes==null||bytes.length<5||bytes.length>ResumeService.MAX_BYTES||
            !new String(bytes,0,5,StandardCharsets.US_ASCII).equals("%PDF-"))return;
        String file=ResumeFileNames.safe(name);
        String token=token(owner.accountId(),type,id,time,file,bytes);
        result.add(new Source(new Choice(type,id,file,time,token),bytes));
    }
    private static String token(String account,String type,String id,LocalDateTime time,String file,byte[] bytes){
        try{
            var digest=MessageDigest.getInstance("SHA-256");
            for(String value:List.of("CareerOS-application-resume-v1",account,type,id==null?"":id,time.toString(),file)){
                byte[] encoded=value.getBytes(StandardCharsets.UTF_8);
                digest.update(java.nio.ByteBuffer.allocate(4).putInt(encoded.length).array());digest.update(encoded);
            }
            digest.update(bytes);return HexFormat.of().formatHex(digest.digest());
        }catch(Exception impossible){throw new IllegalStateException("Unable to identify private PDF version");}
    }
    private static boolean validSource(String type,String id){
        return "PRIMARY".equals(type)&&id==null||"PORTFOLIO".equals(type)&&id!=null&&id.matches("[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}");
    }
    private static boolean validToken(String s){return s!=null&&s.matches("[0-9a-f]{64}");}
    private static Application.ResumeReference reference(Choice c,Instant confirmed){
        return new Application.ResumeReference(c.sourceType(),c.recordId(),c.fileName(),c.uploadedAt(),confirmed,c.versionToken());
    }
    private static ReferenceView view(Application.ResumeReference ref){
        if(ref==null||!validSource(ref.sourceType(),ref.recordId())||ref.uploadedAt()==null)return null;
        return new ReferenceView(ref.sourceType(),ref.recordId(),ResumeFileNames.safe(ref.fileName()),ref.uploadedAt(),ref.submittedConfirmedAt());
    }
    private static Source matching(List<Source> sources,Application.ResumeReference ref){
        if(ref==null||!validSource(ref.sourceType(),ref.recordId())||!validToken(ref.versionToken()))return null;
        return sources.stream().filter(s->ref.sourceType().equals(s.choice().sourceType())&&Objects.equals(ref.recordId(),s.choice().recordId())&&
             Objects.equals(ref.fileName(),s.choice().fileName())&&Objects.equals(ref.uploadedAt(),s.choice().uploadedAt())&&ref.versionToken().equals(s.choice().versionToken())).findFirst().orElse(null);
    }
    static Object exportReference(Object raw){
        if(!(raw instanceof Map<?,?> map)||!(map.get("sourceType") instanceof String type))return null;
        String id=map.get("recordId") instanceof String s?s:null;
        if(!validSource(type,id)||!(map.get("fileName") instanceof String file))return null;
        Object time=map.get("uploadedAt"),confirmed=map.get("submittedConfirmedAt");
        if(!(time instanceof Date||time instanceof LocalDateTime))return null;
        Map<String,Object> safe=new LinkedHashMap<>();safe.put("sourceType",type);safe.put("recordId",id);safe.put("fileName",ResumeFileNames.safe(file));safe.put("uploadedAt",time);
        if(confirmed instanceof Date||confirmed instanceof Instant)safe.put("submittedConfirmedAt",confirmed);
        return safe;
    }
    private static ResponseStatusException invalid(){return new ResponseStatusException(HttpStatus.BAD_REQUEST,"Check the application Resume selection or requirements.");}
    private static ResponseStatusException unavailable(){return new ResponseStatusException(HttpStatus.CONFLICT,"Selected Resume version is no longer available. Refresh and explicitly choose another version.");}
}
