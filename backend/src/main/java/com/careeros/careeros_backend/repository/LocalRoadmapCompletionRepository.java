package com.careeros.careeros_backend.repository;

import com.careeros.careeros_backend.model.LocalRoadmapCompletion;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface LocalRoadmapCompletionRepository extends MongoRepository<LocalRoadmapCompletion,String> {
    java.util.List<LocalRoadmapCompletion> findByIdInAndEmailAndOwnerAccountId(java.util.Collection<String> ids,String email,String ownerAccountId);
    long deleteByIdAndEmailAndOwnerAccountId(String id,String email,String ownerAccountId);
}
