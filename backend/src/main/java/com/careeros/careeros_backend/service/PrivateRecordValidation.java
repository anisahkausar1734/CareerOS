package com.careeros.careeros_backend.service;

import java.net.URI;
import java.util.Locale;
import java.util.Set;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

final class PrivateRecordValidation {
    private PrivateRecordValidation(){}
    static String required(String value,int limit,String label){
        String s=optional(value,limit,label);
        if(s==null)throw bad(label+" is required");
        return s;
    }
    static String optional(String value,int limit,String label){
        if(value==null||value.isBlank())return null;
        String s=value.strip();
        if(s.length()>limit||s.codePoints().anyMatch(c->Character.isISOControl(c)&&c!='\n'&&c!='\r'&&c!='\t'))throw bad(label+" is too long or contains invalid characters");
        return s;
    }
    // Single-line labels and identifiers cannot contain line breaks/control characters.
    static String line(String value,int limit,String label,boolean required){
        if(value==null||value.isBlank()){
            if(required)throw bad(label+" is required");
            if(value!=null&&value.codePoints().anyMatch(Character::isISOControl))throw bad(label+" contains invalid characters");
            return null;
        }
        if(value.codePoints().anyMatch(Character::isISOControl))throw bad(label+" must be a single line");
        return required?required(value,limit,label):optional(value,limit,label);
    }
    static String label(String value,int limit,String name,boolean required){
        String s=line(value,limit,name,required);
        if(s!=null&&s.codePoints().noneMatch(Character::isLetterOrDigit))throw bad(name+" must contain at least one letter or digit");
        return s;
    }
    static String identifier(String value){
        if(value==null||value.length()>128||!value.matches("[A-Za-z0-9._-]+")||value.equals(".")||value.equals(".."))throw bad("Invalid record identifier");
        return value;
    }
    static String https(String value,String label){
        String s=line(value,3500,label,false);
        if(s==null)return null;
        try{
            URI u=URI.create(s);
            if(!"https".equalsIgnoreCase(u.getScheme())||u.getHost()==null||u.getUserInfo()!=null||u.getPort()>65535||u.getPort()==0)throw new IllegalArgumentException();
            String host=u.getHost().toLowerCase(Locale.ROOT);
            if(host.length()>253||!u.getRawAuthority().matches("[A-Za-z0-9.-]+(?::[0-9]+)?")||!host.contains(".")||host.matches("[0-9.]+")||host.contains(":")||host.endsWith(".")||
               host.endsWith(".local")||host.endsWith(".internal")||host.endsWith(".localhost"))throw new IllegalArgumentException();
            for(String part:host.split("\\."))if(!part.matches("[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?"))throw new IllegalArgumentException();
            return s;
        }catch(IllegalArgumentException e){throw bad(label+" must be a valid HTTPS link with a public domain and without embedded credentials");}
    }
    static String repository(String value){
        String s=https(value,"Repository URL");
        if(s==null)return null;
        String host=URI.create(s).getHost().toLowerCase(Locale.ROOT);
        if(host.equals("github.com")||host.equals("www.github.com")){
            // Validate the exact repository shape, never contact GitHub here. Keep original link.
            PublicRepositoryEvidenceService.normalize(s);
        }
        return s;
    }
    static java.util.List<String> uniqueTags(java.util.List<String> values,int limit,String label){
        if(values==null)return java.util.List.of();
        if(values.size()>limit)throw bad("Enter at most "+limit+" "+label.toLowerCase(Locale.ROOT)+" tags");
        var keys=new java.util.HashSet<String>();
        var result=new java.util.ArrayList<String>();
        for(String raw:values){
            String value=label(raw,80,label+" tag",true);
            if(!keys.add(value.replaceAll("(?U)\\s+"," ").trim().toLowerCase(Locale.ROOT)))throw bad("Remove duplicate "+label.toLowerCase(Locale.ROOT)+" tags");
            result.add(value);
        }
        return java.util.List.copyOf(result);
    }
    static String status(String value,Set<String> allowed){
        if(value==null)throw bad("Status is required");
        String result=value.strip().toUpperCase(Locale.ROOT);
        if(!allowed.contains(result))throw bad("Invalid status");
        return result;
    }
    static ResponseStatusException bad(String message){return new ResponseStatusException(HttpStatus.BAD_REQUEST,message);}
}
