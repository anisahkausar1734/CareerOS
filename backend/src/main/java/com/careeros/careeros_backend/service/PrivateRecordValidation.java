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
    static String https(String value,String label){
        String s=optional(value,3500,label);
        if(s==null)return null;
        try{
            URI u=URI.create(s);
            if(!"https".equalsIgnoreCase(u.getScheme())||u.getHost()==null||u.getUserInfo()!=null)throw new IllegalArgumentException();
            return s;
        }catch(IllegalArgumentException e){throw bad(label+" must be a valid HTTPS link without embedded credentials");}
    }
    static String status(String value,Set<String> allowed){
        if(value==null)throw bad("Status is required");
        String result=value.strip().toUpperCase(Locale.ROOT);
        if(!allowed.contains(result))throw bad("Invalid status");
        return result;
    }
    static ResponseStatusException bad(String message){return new ResponseStatusException(HttpStatus.BAD_REQUEST,message);}
}
