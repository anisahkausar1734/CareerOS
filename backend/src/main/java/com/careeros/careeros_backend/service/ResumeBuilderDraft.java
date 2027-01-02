package com.careeros.careeros_backend.service;

import java.lang.reflect.ParameterizedType;
import java.lang.reflect.Type;
import java.time.Instant;
import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.DeserializationFeature;

/** An explicitly edited, private draft. No imported PDF, external listing, AI
 * output, credentials, account identifier, profile mutation or provider call. */
public final class ResumeBuilderDraft {
    private ResumeBuilderDraft(){}
    public record Link(String label,String url){}
    public record Contact(String name,String email,String phone,String location,String headline,List<Link> links){}
    public record Entry(String id,String title,String subtitle,String dates,String location,List<String> bullets){}
    public record Section(String id,String kind,String title,Boolean hidden,List<Entry> entries){}
    public record Draft(String title,String template,String purpose,String targetRole,Contact contact,String summary,List<Section> sections){
        @Override public String toString(){return "PrivateResumeDraft[redacted]";}
    }
    public record SaveRequest(String draftId,Long revision,Draft draft){
        @Override public String toString(){return "PrivateResumeDraftSave[redacted]";}
    }
    @com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.ALWAYS)
    public record Envelope(String draftId,long revision,Draft draft,Instant updatedAt){
        @Override public String toString(){return "PrivateResumeDraftEnvelope[redacted]";}
    }
    private static final Set<String> TEMPLATES=Set.of("CLASSIC_ACADEMIC","MODERN","MINIMAL");
    private static final Set<String> PURPOSES=Set.of("GENERAL","INDUSTRY_INTERNSHIP","RESEARCH_INTERNSHIP","PART_TIME","GRADUATE_JOB","CAMPUS_PLACEMENT","HIGHER_STUDIES");
    private static final Set<String> KINDS=Set.of("EDUCATION","SKILLS","PROJECTS","EXPERIENCE","RESEARCH","CERTIFICATIONS","ACHIEVEMENTS","COURSEWORK","ACTIVITIES","PUBLICATIONS","LANGUAGES","CUSTOM");
    private static final JsonMapper JSON=JsonMapper.builder().enable(DeserializationFeature.FAIL_ON_READING_DUP_TREE_KEY)
        .enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS).build();
    public static final int MAX_JSON_BYTES=128*1024;
    public static final int MAX_TEXT_CHARS=24000;

    /** Called by inbound JSON advice only for this DTO. Exact nested fields and
     * types; unsupported/unknown keys cannot turn into silently stored data. */
    public static void validateRequestShape(JsonNode root){shape(root,SaveRequest.class);}
    private static void shape(JsonNode node,Class<?> type){
        if(node==null||!node.isObject())throw bad();
        var components=type.getRecordComponents();
        Set<String> names=new HashSet<>();
        for(var component:components)names.add(component.getName());
        for(String name:node.propertyNames())if(!names.contains(name))throw bad();
        for(var component:components){
            String name=component.getName();JsonNode value=node.get(name);
            boolean nullable=type==SaveRequest.class&&name.equals("draftId");
            boolean optional=type==Contact.class&&name.equals("headline")||type==Section.class&&name.equals("hidden");
            if(value==null){if(optional)continue;throw bad();}
            if(value.isNull()){if(nullable)continue;throw bad();}
            shapeValue(value,component.getGenericType());
        }
    }
    private static void shapeValue(JsonNode node,Type type){
        if(type==String.class){if(!node.isTextual())throw bad();return;}
        if(type==Long.class){if(!node.isIntegralNumber()||!node.canConvertToLong())throw bad();return;}
        if(type==Boolean.class){if(!node.isBoolean())throw bad();return;}
        if(type instanceof ParameterizedType p&&p.getRawType()==List.class){
            if(!node.isArray())throw bad();
            for(JsonNode item:node){if(item==null||item.isNull())throw bad();shapeValue(item,p.getActualTypeArguments()[0]);}
            return;
        }
        if(type instanceof Class<?> c&&c.isRecord()){shape(node,c);return;}
        throw bad();
    }
    private static final class Budget{
        int chars;
        String text(String value,int max,boolean multiline){
            if(value==null||value.length()>max||value.codePoints().anyMatch(c->
                (Character.isISOControl(c)&&!(multiline&&(c=='\n'||c=='\r'||c=='\t')))||Character.getType(c)==Character.FORMAT||(c>=0xD800&&c<=0xDFFF)))throw bad();
            chars+=value.length();if(chars>MAX_TEXT_CHARS)throw tooLarge();
            return value;
        }
        String id(String id){
            String value=text(id,64,false);
            if(!value.matches("[A-Za-z0-9_-]{1,64}"))throw bad();
            return value;
        }
        String choice(String value,Set<String> allowed){
            String v=text(value,40,false);if(!allowed.contains(v))throw bad();return v;
        }
    }
    private static <T> List<T> bounded(List<T> list,int max){
        if(list==null||list.size()>max||list.stream().anyMatch(Objects::isNull))throw bad();
        return list;
    }
    /** Validate even when called directly, and normalize only omitted optional fields. */
    static Draft checked(Draft d){return checked(d,true);}
    private static Draft checked(Draft d,boolean strictLabels){
        if(d==null||d.contact()==null)throw bad();
        Budget b=new Budget();
        String title=b.text(d.title(),80,false),template=b.choice(d.template(),TEMPLATES),purpose=b.choice(d.purpose(),PURPOSES),role=b.text(d.targetRole(),80,false);
        Contact c=d.contact();String name=b.text(c.name(),150,false),email=b.text(c.email(),150,false),phone=b.text(c.phone(),40,false),location=b.text(c.location(),120,false),headline=b.text(c.headline()==null?"":c.headline(),120,false);
        if(strictLabels)for(String label:List.of(title,role,location,headline))PrivateRecordValidation.label(label,150,"Resume label",false);
        if(!name.isBlank()&&name.codePoints().noneMatch(Character::isLetter))throw bad();
        if(!email.isBlank()&&!AuthInputPolicy.validEmail(email.strip().toLowerCase(Locale.ROOT)))throw bad();
        // A typed international number is a formatting check only, not ownership.
        if(!phone.isBlank())StudentProfileService.normalizeOptionalPhone(phone,strictLabels);
        List<Link> links=new ArrayList<>();
        for(Link l:bounded(c.links(),4)){
            String label=b.text(l.label(),40,false),url=b.text(l.url(),300,false);
            if(strictLabels)PrivateRecordValidation.label(label,40,"Resume link label",false);
            if(!url.isBlank())PrivateRecordValidation.https(url,"Resume link");
            links.add(new Link(label,url));
        }
        String summary=b.text(d.summary(),1200,true);
        var sections=new ArrayList<Section>();Set<String> sectionIds=new HashSet<>(),entryIds=new HashSet<>();
        for(Section s:bounded(d.sections(),12)){
            String id=b.id(s.id());if(!sectionIds.add(id))throw bad();
            String kind=b.choice(s.kind(),KINDS),sectionTitle=b.text(s.title(),80,false);
            if(strictLabels)PrivateRecordValidation.label(sectionTitle,80,"Resume section title",false);
            var entries=new ArrayList<Entry>();
            for(Entry e:bounded(s.entries(),12)){
                String entryId=b.id(e.id());if(!entryIds.add(entryId))throw bad();
                String entryTitle=b.text(e.title(),150,false),subtitle=b.text(e.subtitle(),150,false),
                    dates=b.text(e.dates(),80,false),entryLocation=b.text(e.location(),120,false);
                if(strictLabels)for(String label:List.of(entryTitle,subtitle,entryLocation))PrivateRecordValidation.label(label,150,"Resume entry label",false);
                var bullets=new ArrayList<String>();
                for(String bullet:bounded(e.bullets(),8))bullets.add(b.text(bullet,500,true));
                entries.add(new Entry(entryId,entryTitle,subtitle,dates,entryLocation,List.copyOf(bullets)));
            }
            sections.add(new Section(id,kind,sectionTitle,Boolean.TRUE.equals(s.hidden()),List.copyOf(entries)));
        }
        return new Draft(title,template,purpose,role,new Contact(name,email,phone,location,headline,List.copyOf(links)),summary,List.copyOf(sections));
    }
    static String encode(Draft d){
        String json=JSON.writeValueAsString(checked(d));
        if(json.getBytes(java.nio.charset.StandardCharsets.UTF_8).length>MAX_JSON_BYTES)throw tooLarge();
        return json;
    }
    /** Validate stored data again before presenting or exporting; fail closed
     * for malformed or unexpected data instead of leaking unknown fields. */
    static Draft decode(String json){
        if(json==null||json.length()>MAX_JSON_BYTES||json.getBytes(java.nio.charset.StandardCharsets.UTF_8).length>MAX_JSON_BYTES)
            throw unavailable();
        try{
            JsonNode node=JSON.readTree(json);shape(node,Draft.class);
            return checked(JSON.treeToValue(node,Draft.class),false);
        }catch(RuntimeException ex){throw unavailable();}
    }
    static ResponseStatusException bad(){return new ResponseStatusException(HttpStatus.BAD_REQUEST,"Check the private resume draft fields and limits.");}
    static ResponseStatusException tooLarge(){return new ResponseStatusException(HttpStatus.PAYLOAD_TOO_LARGE,"Private resume draft exceeds the allowed size.");}
    static ResponseStatusException unavailable(){return new ResponseStatusException(HttpStatus.CONFLICT,"Private resume draft could not be confirmed. Refresh and try again.");}
}
