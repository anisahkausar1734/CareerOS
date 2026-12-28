package com.careeros.careeros_backend.repository;

import com.careeros.careeros_backend.model.StudentProfile;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.Optional;

public interface StudentProfileRepository
        extends MongoRepository<StudentProfile, String> {

    Optional<StudentProfile> findByEmail(
            String email
    );
    Optional<StudentProfile> findByEmailAndOwnerAccountId(String email,String ownerAccountId);
    @org.springframework.data.mongodb.repository.Query(value="{ 'email': ?0, 'ownerAccountId': ?1 }",
        fields="{ 'email': 1, 'ownerAccountId': 1, 'fullName': 1, '_id': 0 }")
    Optional<StudentProfile> findNameForOwner(String email,String ownerAccountId);
}