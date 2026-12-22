package com.careeros.careeros_backend.service;
import com.careeros.careeros_backend.security.LocalAccountPolicy;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import java.util.Properties;
import jakarta.mail.*;
import jakarta.mail.internet.*;
@Component
public class LoopbackMailpitDelivery implements AccountMailDelivery{
    private final boolean enabled;
    public LoopbackMailpitDelivery(LocalAccountPolicy policy,@Value("${careeros.auth.mailpit-enabled:false}") boolean enabled){
        if(enabled&&!policy.isLoopback())throw new IllegalStateException("Synthetic mail requires loopback");
        this.enabled=enabled;
    }
    @Override public boolean availableFor(String email){return enabled&&LocalAccountPolicy.isReserved(email);}
    @Override public void send(String email,String purpose,String token){
        if(!availableFor(email))throw new IllegalStateException("Synthetic mail disabled");
        try{
            Properties p=new Properties();p.setProperty("mail.smtp.host","127.0.0.1");p.setProperty("mail.smtp.port","1025");
            p.setProperty("mail.smtp.auth","false");p.setProperty("mail.smtp.connectiontimeout","3000");p.setProperty("mail.smtp.timeout","3000");p.setProperty("mail.smtp.writetimeout","3000");
            Session s=Session.getInstance(p);s.setDebug(false);
            MimeMessage m=new MimeMessage(s);m.setFrom(new InternetAddress("careeros@example.test"));m.setRecipient(Message.RecipientType.TO,new InternetAddress(email));
            m.setSubject("CareerOS synthetic "+purpose);m.setText("Local synthetic account test only. Copy this one-time code into the "+(purpose.equals("VERIFY")?"Verify email":"Reset password")+" screen.\n\n"+token+"\n\nDo not forward or share this code.","UTF-8");
            Transport.send(m);
        }catch(MessagingException e){throw new IllegalStateException("Synthetic mailbox unavailable");}
    }
}
