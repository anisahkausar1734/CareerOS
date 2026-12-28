package com.careeros.careeros_backend.model;
import lombok.*;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

/** Exact-incarnation revision fence; entriesJson contains only reviewed private fields. */
@Data @Builder @NoArgsConstructor @AllArgsConstructor @ToString(onlyExplicitlyIncluded=true)
@Document("help_feedback_logs")
public class HelpFeedbackRecord {
    @Id private String id;
    private String email;
    private String ownerAccountId;
    private Long revision;
    private String entriesJson;
}
