package com.careeros.careeros_backend.model;

import lombok.*;
import java.time.Instant;
import java.util.List;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

/** One bounded account-incarnation document, private deterministic/user plan snapshots. */
@Data @Builder @NoArgsConstructor @AllArgsConstructor @ToString(onlyExplicitlyIncluded=true)
@Document("career_guided_plans")
public class GuidedPlanRecord {
    @Id private String id;
    private String email;
    private String ownerAccountId;
    private Long revision;
    private List<Saved> plans;
    public record Saved(String id,long revision,String planJson,String contextStamp,Instant createdAt,Instant updatedAt){
        @Override public String toString(){return "Saved guided plan[redacted]";}
    }
}
