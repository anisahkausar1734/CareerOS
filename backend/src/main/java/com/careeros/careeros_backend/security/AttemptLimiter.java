package com.careeros.careeros_backend.security;
import java.time.Duration;
import org.springframework.stereotype.Component;
@Component
public class AttemptLimiter {
    private final AuthRateStore store;
    public AttemptLimiter(AuthRateStore store){this.store=store;}
    public void check(String email,String remoteAddress){reserve("login-signup",email,remoteAddress,8,30,Duration.ofMinutes(10));}
    public void emailAction(String purpose,String email,String remoteAddress){reserve("mail-"+purpose,email,remoteAddress,4,20,Duration.ofHours(1));}
    public void tokenAction(String purpose,String remoteAddress){store.reserve("token-"+purpose+"|remote:"+remoteAddress,20,Duration.ofMinutes(10));}
    public void privacyErase(String email,String remoteAddress){reserve("erase",email,remoteAddress,4,12,Duration.ofMinutes(10));}
    public void passwordChange(String email,String remoteAddress){reserve("change",email,remoteAddress,6,20,Duration.ofMinutes(10));}
    private void reserve(String action,String email,String remote,long account,long ip,Duration duration){
        store.reserve(action+"|remote:"+remote,ip,duration);
        store.reserve(action+"|account:"+AccountAccess.normalize(email),account,duration);
    }
}
