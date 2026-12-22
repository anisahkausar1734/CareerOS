package com.careeros.careeros_backend.model;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

/** A private, self-reported milestone check. IDs are generated on the server. */
@Document(collection = "local_roadmap_completions")
public record LocalRoadmapCompletion(@Id String id, String email, String targetRole, String milestoneId) {}
