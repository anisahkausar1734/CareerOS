package com.careeros.careeros_backend.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;


import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Document(collection = "student_profiles")
public class StudentProfile {

    @Id
    private String id;

    @org.springframework.data.mongodb.core.index.Indexed(unique = true)
    private String email;

    @com.fasterxml.jackson.annotation.JsonIgnore
    @lombok.ToString.Exclude
    private String ownerAccountId;

    private String fullName;

    private String phoneNumber;

    private String collegeName;
    @lombok.ToString.Exclude
    private String studentId;

    private String degree;

    private String branch;

    private String currentYear;

    private Integer graduationYear;

    private String dreamRole;

    private Boolean exploring;

    // Optional bounded next achievement, independent of selected role.
    private String nextGoal;
    // Ordered optional goals; first is the legacy scalar primary.
    private List<String> nextGoals;

    private List<String> interests;

    private Integer weeklyHours;

    private List<String> skills;

    private Integer careerReadiness;

    private String currentStage;

    private Boolean skillGapCompleted;

private Boolean roadmapCompleted;

private Boolean resumeAnalysisCompleted;

private Boolean interviewCompleted;

private Boolean applicationsStarted;

private Boolean hasResume;

private List<String> latestMissingSkills;

private List<String> latestPrioritySkills;


}