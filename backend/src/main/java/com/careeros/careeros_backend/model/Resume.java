package com.careeros.careeros_backend.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Document(collection = "resumes")
public class Resume {

    @Id
    private String id;

    @org.springframework.data.mongodb.core.index.Indexed(unique = true)
    private String email;

    @com.fasterxml.jackson.annotation.JsonIgnore
    @lombok.ToString.Exclude
    private String ownerAccountId;

    private String resumeFileName;

    private String resumeUrl;

    private LocalDateTime uploadedAt;

    @com.fasterxml.jackson.annotation.JsonIgnore
    @lombok.ToString.Exclude
    private String resumeText;

    // Minimal extraction metadata from the actual private upload; absent on legacy rows.
    private Integer pageCount;
    private Integer pagesWithUsableText;

    @com.fasterxml.jackson.annotation.JsonIgnore
    @lombok.ToString.Exclude
    private byte[] pdfBytes;

    public Resume(String id,String email,String ownerAccountId,String resumeFileName,String resumeUrl,LocalDateTime uploadedAt,String resumeText,byte[] pdfBytes){
        this(id,email,ownerAccountId,resumeFileName,resumeUrl,uploadedAt,resumeText,null,null,pdfBytes);
    }
}