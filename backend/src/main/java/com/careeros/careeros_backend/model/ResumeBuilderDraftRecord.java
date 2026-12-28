package com.careeros.careeros_backend.model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.*;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;
import java.time.Instant;

/** Fixed one-record owner slot. Draft JSON is server-validated, bounded and
 * never serialized directly or logged. External identity is a random UUID. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@ToString(onlyExplicitlyIncluded=true)
@Document("resume_builder_drafts")
public class ResumeBuilderDraftRecord {
    @Id @JsonIgnore private String id;
    @JsonIgnore private String email;
    @JsonIgnore private String ownerAccountId;
    private String draftId;
    private Long revision;
    private Instant updatedAt;
    @JsonIgnore private String draftJson;
}
