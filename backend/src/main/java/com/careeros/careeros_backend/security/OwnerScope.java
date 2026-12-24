package com.careeros.careeros_backend.security;

import com.careeros.careeros_backend.model.User;
import com.careeros.careeros_backend.service.AccountCredentialStore;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import org.springframework.web.server.ResponseStatusException;

/** Server-captured immutable owner context; never trust owner IDs in request payloads.
 * The compatibility branch for unbound historical rows is available ONLY to
 * preexisting accounts. It does not assign legacy rows to a newly registered account. */
public final class OwnerScope {
    private static final String ATTRIBUTE=OwnerScope.class.getName()+".VERIFIED_OWNER";
    public static final int CURRENT_SCHEMA=1;
    private OwnerScope(){}

    public record Identity(String email,String accountId,long authVersion,boolean legacyUnboundAllowed) {
        /** Null is a legacy-unbound record, not a wildcard for a different incarnation. */
        public boolean canAccess(String ownerAccountId){
            return ownerAccountId==null?legacyUnboundAllowed:accountId.equals(ownerAccountId);
        }
        public boolean matches(User user){
            return user!=null&&supported(user)&&Boolean.TRUE.equals(user.getIsActive())
                &&email.equals(user.getEmail())&&accountId.equals(user.getId())
                &&authVersion==AccountCredentialStore.version(user)
                &&legacyUnboundAllowed==(user.getOwnershipSchema()==null);
        }
    }

    public static boolean supported(User user){
        return user!=null&&(user.getOwnershipSchema()==null||Integer.valueOf(CURRENT_SCHEMA).equals(user.getOwnershipSchema()));
    }

    /** Call only after authentication has checked the account's exact ID/version and activity. */
    public static void bind(HttpServletRequest request,User user){
        if(!supported(user)||!Boolean.TRUE.equals(user.getIsActive())||
            user.getId()==null||user.getId().isBlank()||user.getEmail()==null||user.getEmail().isBlank()||
            !user.getEmail().equals(AccountAccess.normalize(user.getEmail()))||AccountCredentialStore.version(user)<0)
            throw denied();
        request.setAttribute(ATTRIBUTE,new Identity(user.getEmail(),user.getId(),AccountCredentialStore.version(user),user.getOwnershipSchema()==null));
    }

    public static Identity require(String email){
        if(!(RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attributes))
            throw denied();
        Object value=attributes.getRequest().getAttribute(ATTRIBUTE);
        if(!(value instanceof Identity identity)||email==null||!identity.email().equals(AccountAccess.normalize(email)))
            throw denied();
        return identity;
    }
    private static ResponseStatusException denied(){return new ResponseStatusException(HttpStatus.UNAUTHORIZED,"Verified account context required. Sign in again.");}
}
