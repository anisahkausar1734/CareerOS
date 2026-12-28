package com.careeros.careeros_backend.model;
import lombok.*;
import java.util.List;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

/** Bounded private observations only; no source documents or record IDs copied. */
@Data @Builder @NoArgsConstructor @AllArgsConstructor @ToString(onlyExplicitlyIncluded=true)
@Document("career_progress_snapshots")
public class CareerProgressSnapshotRecord {
    @Id private String id;
    private String email;
    private String ownerAccountId;
    private Long revision;
    private List<Saved> snapshots;
    public record Saved(String id,String operationId,long revision,String observationJson){@Override public String toString(){return "Progress snapshot[redacted]";}}
}
