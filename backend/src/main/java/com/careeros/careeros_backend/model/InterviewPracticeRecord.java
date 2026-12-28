package com.careeros.careeros_backend.model;
import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.*;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;
import java.time.Instant;

/** Exact-owner fixed slot. No raw document or external interview model data. */
@Data @Builder @NoArgsConstructor @AllArgsConstructor @ToString(onlyExplicitlyIncluded=true)
@Document("interview_practice_sessions")
public class InterviewPracticeRecord {
    @Id @JsonIgnore private String id;
    @JsonIgnore private String email;
    @JsonIgnore private String ownerAccountId;
    private String sessionId;
    private Long revision;
    private Instant createdAt;
    private Instant updatedAt;
    private Instant completedAt;
    @JsonIgnore private String sessionJson;
}
