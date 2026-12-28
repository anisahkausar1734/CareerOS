package com.careeros.careeros_backend.model;
import com.careeros.careeros_backend.service.AiCopilotProtocol;
import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.*;
import java.time.Instant;
import java.util.List;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

/** Fixed private AI result slot; no raw prompt, full context, credential,
 * provider transcript or external document retained. */
@Data @Builder @NoArgsConstructor @AllArgsConstructor @ToString(onlyExplicitlyIncluded=true)
@Document("career_ai_copilot_results")
public class AiCopilotRecord {
    @Id @JsonIgnore private String id;
    @JsonIgnore private String email;
    @JsonIgnore private String ownerAccountId;
    @JsonIgnore private String fingerprint;
    @JsonIgnore private List<String> operations;
    private String resultId;
    private Long revision;
    private String status;
    private String model;
    private String promptVersion;
    private String feature;
    private String language;
    private Instant createdAt;
    private Instant updatedAt;
    private Instant lastAttemptAt;
    private Instant generatedAt;
    private AiCopilotProtocol.Answer answer;
    private Integer inputTokens;
    private Integer outputTokens;
    @JsonIgnore private Boolean hidden;
}
