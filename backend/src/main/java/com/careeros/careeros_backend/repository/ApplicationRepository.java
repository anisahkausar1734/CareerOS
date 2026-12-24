package com.careeros.careeros_backend.repository;

import com.careeros.careeros_backend.model.Application;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.data.mongodb.repository.Query;

import java.util.List;
import java.util.Optional;

public interface ApplicationRepository
        extends MongoRepository<Application, String> {

    List<Application> findByEmail(String email);
    long countByEmail(String email);

long countByEmailAndStatus(
        String email,
        String status
);
    @Query("{ 'email': ?0, 'ownerAccountId': { '$in': ?1 } }")
    List<Application> findAllOwned(String email,List<String> ownerAccountIds);

    @Query("{ 'email': ?0, '_id': ?1, 'ownerAccountId': { '$in': ?2 } }")
    Optional<Application> findOwnedById(String email,String id,List<String> ownerAccountIds);
}