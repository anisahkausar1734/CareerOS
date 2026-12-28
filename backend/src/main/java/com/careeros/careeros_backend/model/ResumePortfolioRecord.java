package com.careeros.careeros_backend.model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.*;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;
import java.time.LocalDateTime;

/** Separate additional private PDF; never changes the primary resume or its derivatives. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Document("resume_portfolio")
public class ResumePortfolioRecord {
    @Id @JsonIgnore @ToString.Exclude private String id;
    @JsonIgnore @ToString.Exclude private String email;
    @JsonIgnore @ToString.Exclude private String ownerAccountId;
    private String recordId;
    @ToString.Exclude private String label;
    @ToString.Exclude private String fileName;
    private LocalDateTime uploadedAt;
    private Integer pageCount;
    private Integer pagesWithUsableText;
    @JsonIgnore @ToString.Exclude private String resumeText;
    @JsonIgnore @ToString.Exclude private byte[] pdfBytes;
}
