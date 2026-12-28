package com.careeros.careeros_backend.model;
import com.careeros.careeros_backend.service.ProfessionalRecordsData;
import lombok.*;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;
import java.util.List;

/** One exact account-incarnation record, bounded notes and preferences only.
 * Empty deleted records retain revision to prevent stale-write ABA. */
@Data @Builder @NoArgsConstructor @AllArgsConstructor @ToString(onlyExplicitlyIncluded=true)
@Document("professional_records")
public class ProfessionalRecordsRecord {
    @Id private String id;
    private String email;
    private String ownerAccountId;
    private Long revision;
    private List<ProfessionalRecordsData.Entry> entries;
}
