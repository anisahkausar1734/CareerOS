package com.careeros.careeros_backend.model;

import lombok.*;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.LocalDate;
import java.time.Instant;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Document(collection = "applications")
public class Application {

    @Id
    private String id;

    private String email;

    @com.fasterxml.jackson.annotation.JsonIgnore
    @lombok.ToString.Exclude
    private String ownerAccountId;

    private String company;

    private String role;

    private String status;

    private LocalDate applicationDate;

    private String notes;
    private String listingId;
    private String listingUrl;
    private LocalDate savedDate;
    private LocalDate updatedDate;

    // Nullable on historical records; no destructive migration or inferred facts.
    private String opportunityType;
    private String priority;
    private LocalDate deadline;
    private String location;
    private String source;
    private Boolean archived;
    private Long revision;
    private List<StatusTransition> statusHistory;
    private List<Task> tasks;
    private List<Round> rounds;
    private Offer offer;
    // Independent current selection and confirmed historical submission.
    @com.fasterxml.jackson.annotation.JsonIgnore @lombok.ToString.Exclude
    private ResumeReference selectedResume;
    @com.fasterxml.jackson.annotation.JsonIgnore @lombok.ToString.Exclude
    private ResumeReference submittedResume;
    private String requirements;
    private OpportunityDetails opportunityDetails;
    private List<Contact> contacts;
    private List<Communication> communications;
    private List<RoundReflection> roundReflections;
    private OfferDetails offerDetails;
    private List<String> tags;
    private Boolean pinned;
    private Integer reminderLeadDays;

    public record OpportunityDetails(String category,String workMode,String arrangement,String department,String requisitionId,
        String duration,LocalDate startDate,LocalDate endDate,Integer weeklyHours,String academicCompatibility,String academicRequirements,String additionalInformation){
        @Override public String toString(){return "PrivateOpportunityDetails[redacted]";}
    }
    public record Contact(String id,String name,String role,String organization,String email,String profileUrl,String notes){
        @Override public String toString(){return "PrivateContact[redacted]";}
    }
    public record Communication(String id,LocalDate date,String channel,String subject,String summary,String contactId,LocalDate followUpDate,Boolean followUpDone,Boolean responseRecorded){
        @Override public String toString(){return "PrivateCommunication[redacted]";}
    }
    public record RoundReflection(String id,String roundId,LocalDate recordedDate,String topics,String workedWell,String improve,String feedback,String feedbackSource){
        @Override public String toString(){return "PrivateRoundReflection[redacted]";}
    }
    public record OfferDetails(String amount,String currency,String period,String basis,String status,LocalDate receivedDate,String fixedPay,String variablePay,
        String benefits,String workConditions,String learningMentorship,String joiningConditions){
        @Override public String toString(){return "PrivateOfferDetails[redacted]";}
    }

    public record ResumeReference(String sourceType,String recordId,String fileName,java.time.LocalDateTime uploadedAt,
            Instant submittedConfirmedAt,@com.fasterxml.jackson.annotation.JsonIgnore String versionToken) {
        @Override public String toString(){return "PrivateResumeReference[redacted]";}
    }

    public record StatusTransition(String from,String to,Instant at){}
    public record Task(String id,String title,LocalDate dueDate,Boolean completed){}
    public record Round(String id,String title,String type,LocalDate date,String status,String notes){}
    public record Offer(String compensation,LocalDate decisionDeadline,LocalDate joiningDate,String terms){}
}