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
public class LearningResourceResponse {

    private String targetRole;

    private List<String> resources;
    private String status;
    private String message;
    private String nextAction;
    private List<String> supportedRoles;
    private List<Card> cards;
    public record Link(String label, String url) {}
    public record Card(String title,String topic,String category,String state,Integer phase,
                       String practice,List<Link> documentation,String youtubeSearchUrl) {}
}