package com.careeros.careeros_backend.model;
import com.careeros.careeros_backend.service.NotificationData;
import lombok.*;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;
import java.util.List;
@Data @Builder @NoArgsConstructor @AllArgsConstructor @ToString(onlyExplicitlyIncluded=true)
@Document("career_notification_state")
public class NotificationStateRecord {
    @Id private String id;
    private String email;
    private String ownerAccountId;
    private Long revision;
    private NotificationData.Preferences preferences;
    private List<NotificationData.Marker> markers;
}
