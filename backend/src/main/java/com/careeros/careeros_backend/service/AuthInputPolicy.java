package com.careeros.careeros_backend.service;

import java.nio.charset.StandardCharsets;
import java.util.Locale;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

/** Practical, deliberately ASCII account-email syntax. No DNS or ownership claim. */
final class AuthInputPolicy {
    private AuthInputPolicy(){}
    static boolean validEmail(String email){
        if(email==null||email.length()>254||!email.equals(email.toLowerCase(Locale.ROOT)))return false;
        int at=email.indexOf('@');
        if(at<=0||at!=email.lastIndexOf('@')||at>64)return false;
        String local=email.substring(0,at),domain=email.substring(at+1);
        if(!local.matches("[a-z0-9_+%\\-]+(?:\\.[a-z0-9_+%\\-]+)*")||domain.isEmpty())return false;
        String[] labels=domain.split("\\.",-1);
        if(labels.length<2||!labels[labels.length-1].matches("[a-z]{2,63}"))return false;
        for(String label:labels)if(!label.matches("[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?"))return false;
        return true;
    }
    static String signupName(String raw){
        if(raw==null)return "Student"; // Registration UI does not require a name yet.
        if(raw.codePoints().anyMatch(c->Character.isISOControl(c)||c>=0xD800&&c<=0xDFFF))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Optional display name contains invalid characters");
        if(raw.isBlank())return "Student";
        String name=raw.strip();
        if(name.length()>100||name.codePoints().noneMatch(Character::isLetter)
            ||name.codePoints().anyMatch(c->Character.isISOControl(c)||c>=0xD800&&c<=0xDFFF))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Optional display name must contain a letter and be at most 100 characters");
        return name;
    }
    static String confirmedSignupName(String raw){
        if(raw==null||raw.isBlank()||raw.strip().length()>60)throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Enter a display name of at most 60 characters");
        return signupName(raw);
    }
    static boolean validExistingPassword(String password){
        // Do not impose the new registration minimum on login to an existing account.
        return password!=null&&!password.isEmpty()&&password.getBytes(StandardCharsets.UTF_8).length<=72
            &&password.codePoints().noneMatch(c->c>=0xD800&&c<=0xDFFF);
    }
    static boolean validNewPassword(String password){
        return validExistingPassword(password)&&password.codePointCount(0,password.length())>=12&&!password.isBlank()
            &&password.codePoints().noneMatch(Character::isISOControl);
    }
}
