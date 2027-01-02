package com.careeros.careeros_backend.service;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.JsonNode;

/** Typed bounded server-owned state, copied into owner-only history; no
 * raw prompts, private document content, employer claim or model score. */
public final class InterviewPracticeState {
    private InterviewPracticeState(){}
    static final Set<String> MODES=Set.of("GUIDED","SIMULATION"), STATUS=Set.of("IN_PROGRESS","COMPLETED"), REVIEW=Set.of("NEEDS_PRACTICE","OK","CONFIDENT"),
        ACTIONS=Set.of("ANSWER","SKIP","BOOKMARK","NOTE","REVIEW","CONTINUE","REVISIT","COMPLETE");
    static final int MAX_STATE_BYTES=64*1024;
    private static final ObjectMapper JSON=new ObjectMapper();
    public record Context(String role,String level,String studentStage,String targetType,String applicationId,String roundId,String projectId,
        String resumeSource,String resumeRecordId,String resumeUploadedAt){
        @Override public String toString(){return "PrivatePracticeContext[redacted]";}
    }
    public record Response(String questionId,String state,String answer,String selectedOption,String objectiveResult,String selfReview,boolean bookmarked,String note){
        @Override public String toString(){return "PrivatePracticeResponse[redacted]";}
    }
    public record Data(String bankVersion,String mode,String status,Context context,List<String> questionIds,int currentIndex,List<Response> responses){
        @Override public String toString(){return "PrivatePracticeData[redacted]";}
    }
    public record StartRequest(String operationId,String mode,String bankVersion,Context context,List<String> questionIds){
        @Override public String toString(){return "PracticeStart[redacted]";}
    }
    public record Mutation(Long expectedRevision,String action,String questionId,String answer,String selectedOption,String selfReview,Boolean bookmark,String note){
        @Override public String toString(){return "PracticeMutation[redacted]";}
    }
    public record Summary(int total,int answered,int skipped,int unanswered,int objectiveAnswered,Integer objectiveCorrect,int writtenAnswered,int selfReviewed,int savedNoteCount){}
    static Context normalize(Context input){
        if(input==null)throw invalid();
        String level=ApplicationLifecycle.line(input.level(),40,true).toLowerCase(Locale.ROOT);
        level=switch(level){case "beginner"->"Beginner";case "intermediate"->"Intermediate";case "advanced"->"Advanced";case "mixed"->"Mixed";default->throw invalid();};
        String app=identifier(input.applicationId()),project=identifier(input.projectId());
        String round=input.roundId()==null?null:ApplicationLifecycle.id(input.roundId());if(round!=null&&app==null)throw invalid();
        String source=input.resumeSource(),record=input.resumeRecordId(),uploaded=input.resumeUploadedAt();
        if(source==null){if(record!=null||uploaded!=null)throw invalid();}
        else {
            if(!"PRIMARY".equals(source)&&!"PORTFOLIO".equals(source)||"PRIMARY".equals(source)&&record!=null||"PORTFOLIO".equals(source)&&!validUuid(record)||uploaded==null||uploaded.length()>50)throw invalid();
            try{uploaded=LocalDateTime.parse(uploaded).toString();}catch(RuntimeException ex){throw invalid();}
        }
        return new Context(ApplicationLifecycle.line(input.role(),120,false),level,ApplicationLifecycle.line(input.studentStage(),40,false),
            ApplicationLifecycle.line(input.targetType(),80,false),app,round,project,source,record,uploaded);
    }
    private static String identifier(String value){return value==null?null:PrivateRecordValidation.identifier(value);}
    static boolean validUuid(String value){return value!=null&&value.matches("[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}");}
    static Data initial(String bank,String mode,Context context,List<String> ids){
        if(mode==null||!MODES.contains(mode))throw invalid();
        return new Data(bank,mode,"IN_PROGRESS",context,ids,0,ids.stream().map(id->new Response(id,"UNANSWERED",null,null,null,null,false,null)).toList());
    }
    static Data apply(Data data,Mutation request,InterviewPracticeBank bank){
        if(request==null||request.action()==null||!ACTIONS.contains(request.action()))throw invalid();
        boolean active="IN_PROGRESS".equals(data.status());
        String action=request.action();
        if(!active&&Set.of("ANSWER","SKIP","CONTINUE","REVISIT","COMPLETE").contains(action))throw conflict();
        if(!bank.version().equals(data.bankVersion())||data.questionIds().stream().anyMatch(id->bank.question(id)==null))throw conflict();
        int current=data.currentIndex();
        List<Response> responses=new ArrayList<>(data.responses());
        if("COMPLETE".equals(action)){only(request,false,false,false,false,false,false);return new Data(data.bankVersion(),data.mode(),"COMPLETED",data.context(),data.questionIds(),current,List.copyOf(responses));}
        if("CONTINUE".equals(action)){
            only(request,false,false,false,false,false,false);
            if("UNANSWERED".equals(responses.get(current).state())||current+1>=responses.size())throw conflict();
            return new Data(data.bankVersion(),data.mode(),data.status(),data.context(),data.questionIds(),current+1,List.copyOf(responses));
        }
        int index=data.questionIds().indexOf(request.questionId());if(index<0)throw invalid();
        Response previous=responses.get(index);
        var question=bank.question(previous.questionId());
        switch(action){
            case "REVISIT" -> {only(request,true,false,false,false,false,false);current=index;}
            case "ANSWER" -> {
                only(request,true,true,true,false,false,false);if(index!=current)throw conflict();
                String answer=null,option=null,result;
                if("OBJECTIVE".equals(question.kind())){
                    if(request.answer()!=null||request.selectedOption()==null||question.options().stream().noneMatch(o->o.id().equals(request.selectedOption())))throw invalid();
                    option=request.selectedOption();result=option.equals(question.correctOption())?"CORRECT":"INCORRECT";
                }else{
                    if(request.selectedOption()!=null)throw invalid();
                    answer=ApplicationLifecycle.multiline(request.answer(),2000);if(answer==null)throw invalid();result="NOT_SCORED";
                }
                responses.set(index,new Response(previous.questionId(),"ANSWERED",answer,option,result,null,previous.bookmarked(),previous.note()));
            }
            case "SKIP" -> {
                only(request,true,false,false,false,false,false);if(index!=current||!"UNANSWERED".equals(previous.state()))throw conflict();
                responses.set(index,new Response(previous.questionId(),"SKIPPED",null,null,null,null,previous.bookmarked(),previous.note()));
                // Record the skip and move in the same revision-checked mutation.
                // Guided revisits may leave earlier unanswered questions; wrap to
                // those before completing, without reselecting answered/skipped ones.
                int next=-1;
                for(int offset=1;offset<responses.size();offset++){
                    int candidate=(current+offset)%responses.size();
                    if("UNANSWERED".equals(responses.get(candidate).state())){next=candidate;break;}
                }
                if(next<0)return new Data(data.bankVersion(),data.mode(),"COMPLETED",data.context(),data.questionIds(),current,List.copyOf(responses));
                current=next;
            }
            case "REVIEW" -> {
                only(request,true,false,false,true,false,false);
                if(!"ANSWERED".equals(previous.state())||!"WRITTEN".equals(question.kind())||request.selfReview()==null||!REVIEW.contains(request.selfReview()))throw invalid();
                responses.set(index,new Response(previous.questionId(),previous.state(),previous.answer(),previous.selectedOption(),previous.objectiveResult(),request.selfReview(),previous.bookmarked(),previous.note()));
            }
            case "BOOKMARK" -> {
                only(request,true,false,false,false,true,false);if(request.bookmark()==null)throw invalid();
                responses.set(index,new Response(previous.questionId(),previous.state(),previous.answer(),previous.selectedOption(),previous.objectiveResult(),previous.selfReview(),request.bookmark(),previous.note()));
            }
            case "NOTE" -> {
                only(request,true,false,false,false,false,true);
                responses.set(index,new Response(previous.questionId(),previous.state(),previous.answer(),previous.selectedOption(),previous.objectiveResult(),previous.selfReview(),previous.bookmarked(),ApplicationLifecycle.multiline(request.note(),1000)));
            }
            default -> throw invalid();
        }
        return new Data(data.bankVersion(),data.mode(),data.status(),data.context(),data.questionIds(),current,List.copyOf(responses));
    }
    private static void only(Mutation r,boolean id,boolean answer,boolean option,boolean review,boolean bookmark,boolean note){
        if(!id&&r.questionId()!=null||!answer&&r.answer()!=null||!option&&r.selectedOption()!=null||!review&&r.selfReview()!=null||!bookmark&&r.bookmark()!=null||!note&&r.note()!=null)throw invalid();
    }
    static boolean reveal(Data d){return "GUIDED".equals(d.mode())||"COMPLETED".equals(d.status());}
    static Summary summary(Data d){
        int answered=0,skipped=0,objective=0,correct=0,written=0,reviewed=0,notes=0;
        for(Response r:d.responses()){
            if(r.note()!=null&&!r.note().isBlank())notes++;
            if("SKIPPED".equals(r.state()))skipped++;
            if("ANSWERED".equals(r.state())){answered++;if(r.selectedOption()!=null){objective++;if("CORRECT".equals(r.objectiveResult()))correct++;}else{written++;if(r.selfReview()!=null)reviewed++;}}
        }
        return new Summary(d.questionIds().size(),answered,skipped,d.questionIds().size()-answered-skipped,objective,reveal(d)?correct:null,written,reviewed,notes);
    }
    static List<Response> visibleResponses(Data d){
        if(reveal(d))return d.responses();
        return d.responses().stream().map(r->new Response(r.questionId(),r.state(),r.answer(),r.selectedOption(),r.selectedOption()!=null?null:r.objectiveResult(),r.selfReview(),r.bookmarked(),r.note())).toList();
    }
    static String encode(Data data){
        validateStored(data);
        String json=JSON.writeValueAsString(data);
        if(json.getBytes(StandardCharsets.UTF_8).length>MAX_STATE_BYTES)throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Practice session text limit reached; shorten an answer or note.");
        return json;
    }
    public static Data decode(String json){
        try{
            if(json==null||json.length()>MAX_STATE_BYTES||json.getBytes(StandardCharsets.UTF_8).length>MAX_STATE_BYTES)throw conflict();
            Data d=JSON.readValue(json,Data.class);validateStored(d);return d;
        }catch(RuntimeException invalid){throw conflict();}
    }
    /** Privacy export is the typed current student's data, not a simulation answer-key leak. */
    public static Data exportData(String json){
        Data d=decode(json);
        return new Data(d.bankVersion(),d.mode(),d.status(),d.context(),d.questionIds(),d.currentIndex(),visibleResponses(d));
    }
    private static void validateStored(Data d){
        if(d==null||!InterviewPracticeBank.validId(d.bankVersion())||!MODES.contains(d.mode())||!STATUS.contains(d.status())||d.questionIds()==null||d.responses()==null||
          d.questionIds().isEmpty()||d.questionIds().size()>20||d.questionIds().size()!=d.responses().size()||new HashSet<>(d.questionIds()).size()!=d.questionIds().size()||
          d.currentIndex()<0||d.currentIndex()>=d.questionIds().size()||!normalize(d.context()).equals(d.context()))throw conflict();
        for(int i=0;i<d.questionIds().size();i++){
            String id=d.questionIds().get(i);Response r=d.responses().get(i);
            if(!InterviewPracticeBank.validId(id)||r==null||!id.equals(r.questionId())||!Set.of("UNANSWERED","ANSWERED","SKIPPED").contains(r.state())||
               !Objects.equals(r.note(),ApplicationLifecycle.multiline(r.note(),1000)))throw conflict();
            if("ANSWERED".equals(r.state())){
                if(r.selectedOption()!=null){if(!InterviewPracticeBank.validId(r.selectedOption())||r.answer()!=null||r.selfReview()!=null||!Set.of("CORRECT","INCORRECT").contains(r.objectiveResult()))throw conflict();}
                else if(r.answer()==null||!r.answer().equals(ApplicationLifecycle.multiline(r.answer(),2000))||!"NOT_SCORED".equals(r.objectiveResult())||r.selfReview()!=null&&!REVIEW.contains(r.selfReview()))throw conflict();
            }else if(r.answer()!=null||r.selectedOption()!=null||r.objectiveResult()!=null||r.selfReview()!=null)throw conflict();
        }
    }
    public static void validateRequest(JsonNode root,boolean start){
        if(start){
            keys(root,Set.of("operationId","mode","bankVersion","context","questionIds"),Set.of("operationId","mode","bankVersion","context","questionIds"));
            for(String k:List.of("operationId","mode","bankVersion"))text(root.get(k),true);
            JsonNode context=root.get("context");
            Set<String> fields=Set.of("role","level","studentStage","targetType","applicationId","roundId","projectId","resumeSource","resumeRecordId","resumeUploadedAt");
            keys(context,fields,Set.of("level"));for(String field:fields)text(context.get(field),"level".equals(field));
            JsonNode ids=root.get("questionIds");if(!ids.isArray()||ids.size()<1||ids.size()>20)throw invalid();for(JsonNode id:ids)text(id,true);
        }else{
            keys(root,Set.of("expectedRevision","action","questionId","answer","selectedOption","selfReview","bookmark","note"),Set.of("expectedRevision","action"));
            JsonNode rev=root.get("expectedRevision");if(!rev.isIntegralNumber()||!rev.canConvertToLong())throw invalid();
            for(String k:List.of("action","questionId","answer","selectedOption","selfReview","note"))text(root.get(k),"action".equals(k));
            JsonNode mark=root.get("bookmark");if(mark!=null&&!mark.isNull()&&!mark.isBoolean())throw invalid();
        }
    }
    private static void keys(JsonNode root,Set<String> allowed,Set<String> required){
        if(root==null||!root.isObject())throw invalid();for(String k:root.propertyNames())if(!allowed.contains(k))throw invalid();for(String k:required)if(root.get(k)==null||root.get(k).isNull())throw invalid();
    }
    private static void text(JsonNode node,boolean required){if(node==null||node.isNull()){if(required)throw invalid();}else if(!node.isTextual())throw invalid();}
    static ResponseStatusException invalid(){return new ResponseStatusException(HttpStatus.BAD_REQUEST,"Check the selected interview practice details.");}
    static ResponseStatusException conflict(){return new ResponseStatusException(HttpStatus.CONFLICT,"Practice session changed or is unavailable. Refresh and try again.");}
}
