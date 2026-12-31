package com.careeros.careeros_backend.controller;

import com.careeros.careeros_backend.security.AccountAccess;
import com.careeros.careeros_backend.dto.StudentProfileRequest;
import com.careeros.careeros_backend.dto.StudentProfileResponse;
import com.careeros.careeros_backend.service.StudentProfileService;
import lombok.RequiredArgsConstructor;
import com.careeros.careeros_backend.config.HostedBetaPolicy;
import org.springframework.core.env.Environment;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/student-profile")
@RequiredArgsConstructor
public class StudentProfileController {

    private final StudentProfileService
            studentProfileService;
    private final Environment environment;
    private void requireMinimalFullProfile(StudentProfileRequest request){
        if(!HostedBetaPolicy.from(environment).full())return;
        if(request.getPhoneNumber()!=null&&!request.getPhoneNumber().isBlank()||request.getStudentId()!=null&&!request.getStudentId().isBlank())
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Phone and student ID are not needed for this invited workspace");
        request.setPhoneNumber(null);request.setStudentId(null);
    }

    @PostMapping
    public StudentProfileResponse saveProfile(
            @RequestBody
            StudentProfileRequest request
    ) {
        requireMinimalFullProfile(request);
        request.setEmail(AccountAccess.ownOrReject(request.getEmail()));

        return studentProfileService
                .saveProfile(
                        request
                );
    }

    @GetMapping("/{email}")
    public StudentProfileResponse getProfile(
            @PathVariable
            String email
    ) {
        email = AccountAccess.requireEmail(email);

        return studentProfileService
                .getProfile(
                        email
                );
    }

    @PutMapping("/{email}")
public StudentProfileResponse updateProfile(
        @PathVariable String email,
        @RequestBody StudentProfileRequest request
) {
        email = AccountAccess.requireEmail(email);
        requireMinimalFullProfile(request);
        request.setEmail(AccountAccess.ownOrReject(request.getEmail()));

    return studentProfileService
            .updateProfile(
                    email,
                    request
            );
}
}