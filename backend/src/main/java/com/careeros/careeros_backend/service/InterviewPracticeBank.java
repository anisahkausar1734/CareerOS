package com.careeros.careeros_backend.service;
import java.util.*;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

/** One local authored bank; correct option keys never appear in /bank. */
@Component
public class InterviewPracticeBank {
    public record Option(String id,String label){}
    public record Question(String id,String category,String topic,String level,String role,String prompt,String kind,String hint,
        List<String> checkpoints,List<Option> options,String correctOption){}
    public record Catalog(String version,List<Question> questions){}
    public record PublicQuestion(String id,String category,String topic,String level,String role,String prompt,String kind,String hint,
        List<String> checkpoints,List<Option> options){}
    public record PublicCatalog(String version,List<PublicQuestion> questions){}
    public record SessionQuestion(String id,String category,String topic,String level,String role,String prompt,String kind,String hint,
        List<String> checkpoints,List<Option> options,String correctOption){}
    private final String version;
    private final Map<String,Question> questions;
    public InterviewPracticeBank(){this(load());}
    InterviewPracticeBank(Catalog catalog){
        if(catalog==null||!validId(catalog.version())||catalog.questions()==null||catalog.questions().isEmpty()||catalog.questions().size()>1000)
            throw new IllegalStateException("Invalid local interview practice catalog");
        version=catalog.version();Map<String,Question> byId=new LinkedHashMap<>();
        for(Question q:catalog.questions()){
            if(q==null||!validId(q.id())||!bounded(q.category(),80)||!bounded(q.topic(),120)||!bounded(q.level(),40)
                ||q.role()!=null&&!bounded(q.role(),120)||!bounded(q.prompt(),2000)||q.hint()==null||q.hint().length()>1000||
                q.checkpoints()==null||q.checkpoints().size()>10||q.checkpoints().stream().anyMatch(x->!bounded(x,1000))||
                q.options()==null||!Set.of("WRITTEN","OBJECTIVE").contains(q.kind()))throw new IllegalStateException("Invalid local practice question");
            Set<String> optionIds=new HashSet<>();
            for(Option option:q.options())if(option==null||!validId(option.id())||!bounded(option.label(),500)||!optionIds.add(option.id()))throw new IllegalStateException("Invalid local practice options");
            if("OBJECTIVE".equals(q.kind())?(q.options().size()<2||q.options().size()>6||!optionIds.contains(q.correctOption())):(!q.options().isEmpty()||q.correctOption()!=null))
                throw new IllegalStateException("Invalid local objective answer key");
            if(byId.putIfAbsent(q.id(),new Question(q.id(),q.category(),q.topic(),q.level(),q.role(),q.prompt(),q.kind(),q.hint(),List.copyOf(q.checkpoints()),List.copyOf(q.options()),q.correctOption()))!=null)throw new IllegalStateException("Duplicate practice question ID");
        }
        questions=Collections.unmodifiableMap(byId);
    }
    private static Catalog load(){
        try(var in=new ClassPathResource("interview-practice-bank.json").getInputStream()){
            byte[] bytes=in.readNBytes(1024*1024+1);
            if(bytes.length>1024*1024)throw new IllegalStateException("Practice bank exceeds bound");
            return new ObjectMapper().readValue(bytes,Catalog.class);
        }catch(Exception ex){throw new IllegalStateException("Local interview practice bank unavailable");}
    }
    static boolean validId(String id){return id!=null&&id.matches("[A-Za-z0-9_-]{1,64}");}
    private static boolean bounded(String s,int max){return s!=null&&!s.isBlank()&&s.length()<=max;}
    public String version(){return version;}
    Question question(String id){return questions.get(id);}
    List<String> checkedIds(String requested,List<String> ids){
        if(!version.equals(requested))throw new ResponseStatusException(HttpStatus.CONFLICT,"Practice content changed. Refresh the current bank.");
        if(ids==null||ids.isEmpty()||ids.size()>20||new HashSet<>(ids).size()!=ids.size()||ids.stream().anyMatch(x->x==null||!questions.containsKey(x)))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Choose 1 to 20 distinct questions from the current practice bank.");
        return List.copyOf(ids);
    }
    public PublicCatalog publicCatalog(){return new PublicCatalog(version,questions.values().stream().map(q->new PublicQuestion(q.id(),q.category(),q.topic(),q.level(),q.role(),q.prompt(),q.kind(),q.hint(),q.checkpoints(),q.options())).toList());}
    static SessionQuestion sessionQuestion(Question q,boolean revealHints,boolean revealKey){
        return new SessionQuestion(q.id(),q.category(),q.topic(),q.level(),q.role(),q.prompt(),q.kind(),revealHints?q.hint():null,
            revealHints?q.checkpoints():List.of(),q.options(),revealKey?q.correctOption():null);
    }
}
