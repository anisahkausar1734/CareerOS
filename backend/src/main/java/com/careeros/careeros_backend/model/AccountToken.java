package com.careeros.careeros_backend.model;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.index.Indexed;
import java.time.Instant;
@Document(collection="account_tokens")
public record AccountToken(@Id String id,String email,String accountId,String purpose,@Indexed(unique=true) String digest,long authVersion,@Indexed(expireAfter="0s") Instant expiresAt){@Override public String toString(){return "AccountToken[redacted]";}}
