package com.careeros.careeros_backend.service;

import java.util.*;
import java.time.LocalDate;
import tools.jackson.databind.JsonNode;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

/** Student-reported credentials; never verified or fetched by CareerOS. */
public final class ProfessionalRecordsData {
    private ProfessionalRecordsData(){}
    static final int MAX_ENTRIES=20;
    static final Set<String> TYPES=Set.of("CERTIFICATE","ACHIEVEMENT","AWARD","COMPETITION","COURSE","WORKSHOP","PUBLICATION","OTHER");
    static final Set<String> FIELDS=Set.of("id","title","type","issuer","issueDate","expiryDate","credentialId","verificationUrl","skills","description");
    public record Entry(String id,String title,String type,String issuer,String issueDate,String expiryDate,String credentialId,String verificationUrl,List<String> skills,String description){
        @Override public String toString(){return "Professional record[redacted]";}
    }
    public record SaveRequest(Long expectedRevision,List<Entry> entries){
        @Override public String toString(){return "Professional records save[redacted]";}
    }
    public record View(long revision,List<Entry> entries){
        @Override public String toString(){return "Professional records view[redacted]";}
    }
    static ResponseStatusException invalid(){return new ResponseStatusException(HttpStatus.BAD_REQUEST,"Check credential title, category, dates, safe HTTPS link and bounded fields.");}
    static ResponseStatusException unavailable(){return new ResponseStatusException(HttpStatus.CONFLICT,"Saved professional records could not be validated. Refresh before editing.");}
    static String plain(String value,int max,boolean multiline,boolean required){
        if(value==null)value="";
        if(value.length()>max||value.codePoints().anyMatch(c->Character.getType(c)==Character.FORMAT||c>=0xd800&&c<=0xdfff||Character.isISOControl(c)&&!(multiline&&(c=='\n'||c=='\r'||c=='\t'))))throw invalid();
        value=value.replace("\r\n","\n").replace('\r','\n').strip();
        if(required&&value.isEmpty())throw invalid();return value;
    }
    static String date(String raw){
        if(raw==null||raw.isEmpty())return null;
        try{if(!raw.matches("[0-9]{4}-[0-9]{2}-[0-9]{2}")||!LocalDate.parse(raw).toString().equals(raw)||raw.startsWith("0000"))throw invalid();return raw;}catch(RuntimeException e){throw invalid();}
    }
    static List<Entry> entries(List<Entry> values){
        if(values==null||values.size()>MAX_ENTRIES)throw invalid();
        Set<String> ids=new HashSet<>();List<Entry> result=new ArrayList<>();
        for(Entry e:values){
            if(e==null||e.id()==null||!e.id().matches("[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}")||!ids.add(e.id())||e.type()==null||!TYPES.contains(e.type()))throw invalid();
            String issue=date(e.issueDate()),expiry=date(e.expiryDate());
            if(issue!=null&&expiry!=null&&expiry.compareTo(issue)<0)throw invalid();
            String url=PrivateRecordValidation.https(plain(e.verificationUrl(),500,false,false),"Credential URL");
            List<String> skills=e.skills()==null?List.of():e.skills();
            if(skills.size()>10)throw invalid();Set<String> keys=new HashSet<>();List<String> normalized=new ArrayList<>();
            for(String skill:skills){String v=plain(skill,80,false,true);if(!keys.add(v.replaceAll("\\s+"," ").toLowerCase(Locale.ROOT)))throw invalid();normalized.add(v);}
            result.add(new Entry(e.id(),plain(e.title(),150,false,true),e.type(),plain(e.issuer(),120,false,false),issue,expiry,plain(e.credentialId(),120,false,false),url,List.copyOf(normalized),plain(e.description(),500,true,false)));
        }
        return List.copyOf(result);
    }
    public static void validateRequest(JsonNode root){
        if(root==null||!root.isObject()||!new HashSet<>(root.propertyNames()).equals(Set.of("expectedRevision","entries")))throw invalid();
        JsonNode rev=root.get("expectedRevision"),items=root.get("entries");if(!rev.isIntegralNumber()||!rev.canConvertToLong()||!items.isArray()||items.size()>MAX_ENTRIES)throw invalid();
        for(JsonNode e:items){
            if(!e.isObject()||!FIELDS.containsAll(e.propertyNames())||e.get("id")==null||e.get("title")==null||e.get("type")==null)throw invalid();
            for(String field:e.propertyNames()){
                JsonNode n=e.get(field);
                if(field.equals("skills")){if(!n.isNull()&&(!n.isArray()||n.size()>10))throw invalid();if(n.isArray())for(JsonNode skill:n)if(!skill.isTextual())throw invalid();}
                else if(!n.isTextual()&&(!n.isNull()||Set.of("id","title","type").contains(field)))throw invalid();
            }
        }
    }
    static String string(Map<?,?> m,String field){
        Object v=m.get(field);if(v==null)return null;if(!(v instanceof String s))throw invalid();return s;
    }
    static List<Entry> exportEntries(Object raw){
        try{
            if(!(raw instanceof List<?> list)||list.size()>MAX_ENTRIES)throw invalid();List<Entry> entries=new ArrayList<>();
            for(Object v:list){
                if(!(v instanceof Map<?,?> m)||!(m.get("skills") instanceof List<?> skills)||!skills.stream().allMatch(String.class::isInstance))throw invalid();
                entries.add(new Entry(string(m,m.containsKey("_id")?"_id":"id"),string(m,"title"),string(m,"type"),string(m,"issuer"),string(m,"issueDate"),string(m,"expiryDate"),string(m,"credentialId"),string(m,"verificationUrl"),skills.stream().map(String.class::cast).toList(),string(m,"description")));
            }
            return entries(entries);
        }catch(RuntimeException e){throw unavailable();}
    }
}
