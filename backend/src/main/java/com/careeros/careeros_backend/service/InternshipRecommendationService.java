package com.careeros.careeros_backend.service;

import com.careeros.careeros_backend.dto.JobListing;
import com.careeros.careeros_backend.dto.JobRecommendationResponse;
import com.careeros.careeros_backend.dto.JobSearchRequest;
import com.careeros.careeros_backend.exception.UserNotFoundException;
import com.careeros.careeros_backend.model.User;
import com.careeros.careeros_backend.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class InternshipRecommendationService {

    private final UserRepository userRepository;

    private final JSearchJobProvider jobProvider;

   public JobRecommendationResponse
getInternships(
            String email
    ) {

        User user =
                userRepository
                        .findByEmail(email)
                        .orElseThrow(
                                () -> new UserNotFoundException(
                                        "User not found"
                                )
                        );

        String targetRole =
                user.getTargetRole();

        if (targetRole == null ||
                targetRole.isBlank()) {

            targetRole =
                    "Software Engineer";
        }

        JobSearchRequest search = new JobSearchRequest();
        search.setRole(targetRole);
        List<JobListing> jobs = jobProvider.search(search, true);

        return JobRecommendationResponse
                .builder()
                .targetRole(targetRole)
                .jobs(jobs)
                .build();
    }

    public JobRecommendationResponse searchJobs(
            JobSearchRequest request
    ) {

        List<JobListing> jobs = jobProvider.search(request, true);

        return JobRecommendationResponse
                .builder()
                .targetRole(
                        request.getRole()
                )
                .jobs(jobs)
                .build();
    }
}