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
    @lombok.ToString.Exclude private String providerDescription;
    private Boolean providerDescriptionTruncated;

    public JobListing(String id,String source,String publisher,String employmentType,String postedAt,Boolean remote,
                      String title,String company,String location,String applyLink,String description,
                      java.util.List<String> roleTerms,java.util.List<String> declaredSkillTerms){
        this(id,source,publisher,employmentType,postedAt,remote,title,company,location,applyLink,description,roleTerms,declaredSkillTerms,null,null);
    }
}