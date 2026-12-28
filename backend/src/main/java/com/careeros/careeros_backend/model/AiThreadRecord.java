package com.careeros.careeros_backend.model;

import com.careeros.careeros_backend.service.AiThreadService;
import lombok.*;
import java.util.List;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

/** One bounded account-incarnation document. No copied answers or summaries. */
@Data @Builder @NoArgsConstructor @AllArgsConstructor @ToString(onlyExplicitlyIncluded=true)
@Document("career_ai_conversations")
public class AiThreadRecord {
    @Id private String id;
    private String email;
    private String ownerAccountId;
    private Long revision;
    private List<AiThreadService.View> threads;
}
