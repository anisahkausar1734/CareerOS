package com.careeros.careeros_backend.sessionvalidation;

import com.careeros.careeros_backend.security.AuthSessionGuard;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import org.bson.Document;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextImpl;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.csrf.DefaultCsrfToken;
import org.springframework.security.web.csrf.HttpSessionCsrfTokenRepository;
import org.springframework.session.MapSession;
import org.springframework.session.Session;

/** Explicit primitive BSON only. Never Java deserialization, polymorphic JSON or raw cookie IDs. */
final class StrictSessionCodec {
    static final String CONTEXT=HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY;
    static final String CSRF=HttpSessionCsrfTokenRepository.class.getName()+".CSRF_TOKEN";
    static final String ACCOUNT=AuthSessionGuard.INCARNATION_ATTRIBUTE;
    static final String VERSION=AuthSessionGuard.VERSION_ATTRIBUTE;
    static final String ISSUED=AuthSessionGuard.ISSUED_AT_ATTRIBUTE;
    private static final Set<String> ATTRS=Set.of(CONTEXT,CSRF,ACCOUNT,VERSION,ISSUED);
    private static final Set<String> BASE=Set.of("_id","schema","revision","createdAt","lastAccessedAt","expiresAt","idleSeconds");
    private static final Set<String> DOC_KEYS=Set.of("_id","schema","revision","createdAt","lastAccessedAt","expiresAt","idleSeconds","authentication","csrf");
    static final Duration MAX_AGE=Duration.ofMillis(AuthSessionGuard.MAX_AUTH_AGE_MILLIS);
    static final Duration MAX_IDLE=Duration.ofMinutes(30);

    static boolean validId(String id){return id!=null&&id.matches("[A-Za-z0-9_-]{43}");}
    static String hashId(String id){
        if(!validId(id))throw invalid();
        try{return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(id.getBytes(StandardCharsets.US_ASCII)));}
        catch(java.security.NoSuchAlgorithmException impossible){throw new IllegalStateException("Session digest unavailable");}
    }

    static Document encode(Session s,long revision,Instant now){
        check(revision>=1&&ATTRS.containsAll(s.getAttributeNames()));
        Instant created=millis(s.getCreationTime()),last=millis(s.getLastAccessedTime());
        Duration idle=s.getMaxInactiveInterval();
        check(created.compareTo(last)<=0&&last.compareTo(millis(now))<=0&&validIdle(idle));
        Document d=new Document("_id",hashId(s.getId())).append("schema",1).append("revision",revision)
            .append("createdAt",Date.from(created)).append("lastAccessedAt",Date.from(last))
            .append("idleSeconds",Math.toIntExact(idle.getSeconds()));
        Instant expiry=minimum(last.plus(idle),created.plus(MAX_AGE));
        Object context=s.getAttribute(CONTEXT),account=s.getAttribute(ACCOUNT),version=s.getAttribute(VERSION),issued=s.getAttribute(ISSUED);
        if(context!=null||account!=null||version!=null||issued!=null){
            check(context instanceof SecurityContextImpl && account instanceof String && version instanceof Long && issued instanceof Long);
            requireAccount((String)account,(Long)version,(Long)issued,created,millis(now));
            var auth=((SecurityContextImpl)context).getAuthentication();
            check(auth instanceof UsernamePasswordAuthenticationToken&&auth.isAuthenticated()
                &&auth.getPrincipal() instanceof String&&auth.getCredentials()==null&&auth.getDetails()==null
                &&auth.getAuthorities().equals(List.of(new SimpleGrantedAuthority("ROLE_STUDENT"))));
            String email=(String)auth.getPrincipal();requireEmail(email);
            d.append("authentication",new Document("email",email).append("accountId",account)
                .append("authVersion",version).append("issuedAtMillis",issued));
            expiry=minimum(expiry,Instant.ofEpochMilli((Long)issued).plus(MAX_AGE));
        }
        Object token=s.getAttribute(CSRF);
        if(token!=null){
            check(token instanceof DefaultCsrfToken);
            DefaultCsrfToken t=(DefaultCsrfToken)token;
            check("X-CSRF-TOKEN".equals(t.getHeaderName())&&"_csrf".equals(t.getParameterName()));
            requireCsrf(t.getToken());
            d.append("csrf",t.getToken());
        }
        check(expiry.isAfter(now));
        return d.append("expiresAt",Date.from(expiry));
    }

    static MapSession decode(String rawId,Document d,Instant now){
        check(validId(rawId)&&d.keySet().containsAll(BASE)&&DOC_KEYS.containsAll(d.keySet()));
        check(hashId(rawId).equals(d.get("_id"))&&Integer.valueOf(1).equals(d.get("schema"))
            &&d.get("revision") instanceof Long revision&&revision>=1);
        check(d.get("createdAt") instanceof Date&&d.get("lastAccessedAt") instanceof Date
            &&d.get("expiresAt") instanceof Date&&d.get("idleSeconds") instanceof Integer);
        Instant created=d.getDate("createdAt").toInstant(),last=d.getDate("lastAccessedAt").toInstant();
        Duration idle=Duration.ofSeconds(d.getInteger("idleSeconds"));check(validIdle(idle)&&created.compareTo(last)<=0&&last.compareTo(millis(now))<=0);
        MapSession session=new MapSession(rawId);session.setCreationTime(created);session.setLastAccessedTime(last);session.setMaxInactiveInterval(idle);
        if(d.containsKey("authentication")){
            check(d.get("authentication") instanceof Document);
            Document a=(Document)d.get("authentication");
            check(a.keySet().equals(Set.of("email","accountId","authVersion","issuedAtMillis"))
                &&a.get("email") instanceof String&&a.get("accountId") instanceof String
                &&a.get("authVersion") instanceof Long&&a.get("issuedAtMillis") instanceof Long);
            String email=a.getString("email"),account=a.getString("accountId");
            Long version=a.getLong("authVersion"),issued=a.getLong("issuedAtMillis");
            requireEmail(email);requireAccount(account,version,issued,created,millis(now));
            session.setAttribute(CONTEXT,new SecurityContextImpl(UsernamePasswordAuthenticationToken.authenticated(email,null,List.of(new SimpleGrantedAuthority("ROLE_STUDENT")))));
            session.setAttribute(ACCOUNT,account);session.setAttribute(VERSION,version);session.setAttribute(ISSUED,issued);
        }
        if(d.containsKey("csrf")){
            check(d.get("csrf") instanceof String);
            String token=d.getString("csrf");requireCsrf(token);
            session.setAttribute(CSRF,new DefaultCsrfToken("X-CSRF-TOKEN","_csrf",token));
        }
        // Re-derive expiration and require exact metadata; a changed or malformed document is denied.
        Document recomputed=encode(session,d.getLong("revision"),now);
        check(recomputed.getDate("expiresAt").equals(d.getDate("expiresAt")));
        return session;
    }
    private static void requireAccount(String id,long version,long issued,Instant created,Instant now){
        check(id.length()>0&&id.length()<=254&&id.matches("[A-Za-z0-9@._+/-]+")&&version>=0&&issued>=created.toEpochMilli()&&issued<=now.toEpochMilli());
    }
    private static void requireEmail(String email){
        check(email.length()<=254&&email.equals(email.toLowerCase(Locale.ROOT))&&email.matches("[a-z0-9._+\\-]+@[a-z0-9.\\-]+\\.[a-z]{2,63}"));
    }
    private static void requireCsrf(String token){
        check(token.matches("[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}"));
    }
    private static boolean validIdle(Duration idle){return idle!=null&&!idle.isNegative()&&!idle.isZero()&&idle.getNano()==0&&idle.compareTo(MAX_IDLE)<=0;}
    private static Instant minimum(Instant a,Instant b){return a.isBefore(b)?a:b;}
    private static Instant millis(Instant i){return Instant.ofEpochMilli(i.toEpochMilli());}
    private static void check(boolean condition){if(!condition)throw invalid();}
    private static IllegalArgumentException invalid(){return new IllegalArgumentException("Session state is not in the supported schema");}
}
