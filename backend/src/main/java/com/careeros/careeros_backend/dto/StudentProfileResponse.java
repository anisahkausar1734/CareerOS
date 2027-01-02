package com.careeros.careeros_backend.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class StudentProfileResponse {

    private String email;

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
}