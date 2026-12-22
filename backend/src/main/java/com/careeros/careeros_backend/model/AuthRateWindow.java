package com.careeros.careeros_backend.model;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.index.Indexed;
import java.time.Instant;
@Document(collection="auth_rate_windows")
public record AuthRateWindow(@Id String id,long count,@Indexed(expireAfter="0s") Instant expiresAt){}
