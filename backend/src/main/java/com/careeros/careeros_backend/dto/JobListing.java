package com.careeros.careeros_backend.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class JobListing {

    private String id;
    private String source;
    private String publisher;
    private String employmentType;
    private String postedAt;
    private Boolean remote;

    private String title;

    private String company;

    private String location;

    private String applyLink;

    private String description;
    private java.util.List<String> roleTerms;
    private java.util.List<String> declaredSkillTerms;
}