package com.careeros.careeros_backend.service;

import com.careeros.careeros_backend.security.AccountAccess;
import com.careeros.careeros_backend.security.AuthRateStore;
import tools.jackson.databind.json.JsonMapper;
import java.util.List;
import java.util.Map;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Only constructed by the closed loopback mail validation configuration.
 * Production student email delivery requires a separate release review.
 * Reviewed invite-only beta also uses this transport with exactly its configured recipients.
 */
final class BrevoMailTransport implements AccountMailDelivery {
    private static final URI ENDPOINT=URI.create("https://api.brevo.com/v3/smtp/email");
    private final String sender,key;
    private final Set<String> recipients;
    private final AuthRateStore rate;
    private final RequestSender requests;
    @FunctionalInterface interface RequestSender {int send(HttpRequest req)throws IOException,InterruptedException;}
    BrevoMailTransport(String sender,String key,Set<String> allowed,AuthRateStore rate) {
        this(sender,key,allowed,rate,httpSender(),3);
    }
    BrevoMailTransport(String sender,String key,Set<String> allowed,AuthRateStore rate,int maxRecipients){this(sender,key,allowed,rate,httpSender(),maxRecipients);}
    BrevoMailTransport(String sender,String key,Set<String> allowed,AuthRateStore rate,RequestSender transport) {this(sender,key,allowed,rate,transport,3);}
    BrevoMailTransport(String sender,String key,Set<String> allowed,AuthRateStore rate,RequestSender transport,int maxRecipients) {
        this.sender=AccountAccess.normalize(sender);
        this.key=key;
        this.recipients=allowed.stream().map(AccountAccess::normalize).collect(Collectors.toUnmodifiableSet());
        this.rate=rate;this.requests=transport;
        if (!AuthService.validEmail(this.sender)||key==null||key.isBlank()||key.length()>500||key.chars().anyMatch(c->c<33||c>126)||
            (maxRecipients!=3&&maxRecipients!=5)||this.recipients.size()>maxRecipients||this.recipients.isEmpty()||this.recipients.stream().anyMatch(e->!AuthService.validEmail(e))) throw new IllegalArgumentException("Mail transport configuration invalid");
    }
    private static RequestSender httpSender(){
        HttpClient client=HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NEVER).connectTimeout(Duration.ofSeconds(5)).build();
        return req->client.send(req,HttpResponse.BodyHandlers.discarding()).statusCode();
    }
    @Override public boolean availableFor(String email){return recipients.contains(AccountAccess.normalize(email));}
    @Override public void send(String email,String purpose,String token){
        email=AccountAccess.normalize(email);
        if(!availableFor(email)||!Set.of("VERIFY","RESET").contains(purpose)||token==null||!token.matches("[A-Za-z0-9_-]{43}"))throw new IllegalArgumentException("Mail delivery rejected");
        // Deliberately small durable budgets, including failed attempts; never automatically retry.
        rate.reserve("mail-brevo-global-daily",20,Duration.ofDays(1));
        rate.reserve("mail-brevo-global-period",200,Duration.ofDays(30));
        String subject="VERIFY".equals(purpose)?"CareerOS email verification":"CareerOS password reset";
        String body="Use this one-time code in CareerOS. Do not share it.\n\n"+token;
        try {
            String json=JsonMapper.builder().build().writeValueAsString(Map.of(
                "sender",Map.of("email",sender,"name","CareerOS"),
                "to",List.of(Map.of("email",email,"contactPixelTrackingConsent",false)),"subject",subject,"textContent",body));
            // Fixed endpoint, no redirects, no query/URL credentials, no response body retained.
            HttpRequest req=HttpRequest.newBuilder(ENDPOINT).timeout(Duration.ofSeconds(10)).header("api-key",key)
                .header("Content-Type","application/json").POST(HttpRequest.BodyPublishers.ofString(json)).build();
            if(requests.send(req)!=201)throw new IllegalStateException("Mail delivery unavailable");
        }catch(InterruptedException ignored){Thread.currentThread().interrupt();throw new IllegalStateException("Mail delivery unavailable");}
        catch(Exception ignored){throw new IllegalStateException("Mail delivery unavailable");}
    }
}
