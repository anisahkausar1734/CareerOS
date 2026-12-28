package com.careeros.careeros_backend.model;
import com.careeros.careeros_backend.service.CareerExplorerData;
import lombok.*;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;
import java.util.List;

/** One exact account-incarnation record, bounded notes and preferences only.
 * Empty deleted records retain revision to prevent stale-write ABA. */
@Data @Builder @NoArgsConstructor @AllArgsConstructor @ToString(onlyExplicitlyIncluded=true)
@Document("career_explorer_saved")
public class CareerExplorerSavedRecord {
    @Id private String id;
    private String email;
    private String ownerAccountId;
    private Long revision;
    private List<CareerExplorerData.Entry> entries;
    private List<String> preferences;
}
