package com.careeros.careeros_backend.service;

import com.careeros.careeros_backend.dto.StudentProfileRequest;
import com.careeros.careeros_backend.dto.StudentProfileResponse;
import com.careeros.careeros_backend.model.StudentProfile;
import com.careeros.careeros_backend.repository.StudentProfileRepository;
import lombok.RequiredArgsConstructor;
import com.careeros.careeros_backend.security.OwnerScope;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class StudentProfileService {

    private final StudentProfileRepository
            studentProfileRepository;
    private final com.careeros.careeros_backend.repository.ResumeRepository resumeRepository;
    private final MongoTemplate mongo;

   
    public StudentProfileResponse saveProfile(
            StudentProfileRequest request
    ) {
        validateProfile(request);

        var owner=OwnerScope.require(request.getEmail());
        StudentProfile profile=OwnedStudentRecords.profile(studentProfileRepository,owner.email())
            .orElseGet(()->StudentProfile.builder().email(owner.email()).ownerAccountId(owner.accountId()).build());

        profile.setFullName(
                request.getFullName()
        );

        profile.setPhoneNumber(
                normalizeOptionalPhone(request.getPhoneNumber())
        );

        profile.setStudentId(normalizeStudentId(request.getStudentId()));
        profile.setCollegeName(
                request.getCollegeName()
        );

        profile.setDegree(
                request.getDegree()
        );

        profile.setBranch(
                request.getBranch()
        );

        profile.setCurrentYear(
                normalizeYearup(request.getCurrentYear())
        );

        profile.setGraduationYear(
                request.getGraduationYear()
        );

        applyGoal(profile, request);

        profile.setSkills(
                request.getSkills()
        );

        profile.setHasResume(OwnedStudentRecords.hasResume(resumeRepository,profile.getEmail()));



if (profile.getSkillGapCompleted() == null) {
    profile.setSkillGapCompleted(false);
}

if (profile.getRoadmapCompleted() == null) {
    profile.setRoadmapCompleted(false);
}

if (profile.getResumeAnalysisCompleted() == null) {
    profile.setResumeAnalysisCompleted(false);
}

if (profile.getInterviewCompleted() == null) {
    profile.setInterviewCompleted(false);
}

if (profile.getApplicationsStarted() == null) {
    profile.setApplicationsStarted(false);
}

profile.setCareerReadiness(
        calculateReadiness(profile)
);
        profile.setCurrentStage(
                "PROFILE_COMPLETED"
        );

        StudentProfile savedProfile = persist(profile);


        return mapToResponse(
                savedProfile
        );
    }

    public StudentProfileResponse getProfile(
            String email
    ) {

        StudentProfile profile =
                OwnedStudentRecords.profile(studentProfileRepository,email)
                        .orElseThrow(
                                () ->
                                        new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.NOT_FOUND, "Profile not found")
                        );

        return mapToResponse(
                profile
        );

    }


public StudentProfileResponse updateProfile(
        String email,
        StudentProfileRequest request
) {
    validateProfile(request);

    StudentProfile profile =
            OwnedStudentRecords.profile(studentProfileRepository,email)
                    .orElseThrow(
                            () -> new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.NOT_FOUND, "Profile not found")
                    );

    profile.setFullName(
            request.getFullName()
    );

    profile.setPhoneNumber(
            normalizeOptionalPhone(request.getPhoneNumber())
    );

    profile.setStudentId(normalizeStudentId(request.getStudentId()));
        profile.setCollegeName(
            request.getCollegeName()
    );

    profile.setDegree(
            request.getDegree()
    );

    profile.setBranch(
            request.getBranch()
    );

    profile.setCurrentYear(
            normalizeYearup(request.getCurrentYear())
    );

    profile.setGraduationYear(
            request.getGraduationYear()
    );

    applyGoal(profile, request);

    profile.setSkills(
            request.getSkills()
    );

    profile.setHasResume(OwnedStudentRecords.hasResume(resumeRepository,profile.getEmail()));

    profile.setCareerReadiness(
            calculateReadiness(profile)
    );

    StudentProfile updatedProfile = persist(profile);

    return mapToResponse(
            updatedProfile
    );
}


private StudentProfile persist(StudentProfile profile) {
    // An unbound legacy row may be edited by its preexisting account; never
    // silently claim it or replace another incarnation's row.
    if(profile.getId()==null) {
        if(!OwnerScope.require(profile.getEmail()).accountId().equals(profile.getOwnerAccountId()))throw OwnedStudentRecords.conflict();
        try{return studentProfileRepository.insert(profile);}
        catch(DuplicateKeyException blocked){throw OwnedStudentRecords.conflict();}
    }
    Update change=new Update().set("fullName",profile.getFullName()).set("phoneNumber",profile.getPhoneNumber())
        .set("studentId",profile.getStudentId()).set("collegeName",profile.getCollegeName())
        .set("degree",profile.getDegree()).set("branch",profile.getBranch()).set("currentYear",profile.getCurrentYear())
        .set("graduationYear",profile.getGraduationYear()).set("dreamRole",profile.getDreamRole())
        .set("exploring",profile.getExploring()).set("nextGoal",profile.getNextGoal()).set("interests",profile.getInterests()).set("weeklyHours",profile.getWeeklyHours())
        .set("skills",profile.getSkills()).set("hasResume",profile.getHasResume()).set("careerReadiness",profile.getCareerReadiness())
        .set("currentStage",profile.getCurrentStage());
    var saved=mongo.findAndModify(OwnedStudentRecords.exactRow(profile.getEmail(),profile.getId(),profile.getOwnerAccountId()),
        change,FindAndModifyOptions.options().returnNew(true),StudentProfile.class);
    if(saved==null)throw OwnedStudentRecords.conflict();
    return saved;
}

public Integer calculateReadiness(
        StudentProfile profile
) {

    int score = 10;

    if(Boolean.TRUE.equals(
            profile.getSkillGapCompleted()
    )) {
        score += 20;
    }

    if(Boolean.TRUE.equals(
            profile.getRoadmapCompleted()
    )) {
        score += 25;
    }

    if(Boolean.TRUE.equals(
           profile.getResumeAnalysisCompleted()
    )) {
        score += 20;
    }

    if(Boolean.TRUE.equals(
            profile.getInterviewCompleted()
    )) {
        score += 15;
    }

    if(Boolean.TRUE.equals(
           profile.getApplicationsStarted()
    )) {
        score += 10;
    }

    return score;
}

    private static String normalizeYearup(String year) {
        if (year == null) return "Unknown";
        return switch (year.trim().toLowerCase(java.util.Locale.ROOT).replaceAll("\\s+", " ")) {
            case "1", "1st", "1st year", "first", "first year", "year 1" -> "1st Year";
            case "2", "2nd", "2nd year", "second", "second year", "year 2" -> "2nd Year";
            case "3", "3rd", "3rd year", "third", "third year", "year 3" -> "3rd Year";
            case "4", "4th", "4th year", "fourth", "fourth year", "final", "final year", "year 4" -> "4th Year";
            default -> "Unknown";
        };
    }

    private static final java.util.Set<String> NEXT_GOALS = java.util.Set.of(
        "EXPLORE_CAREERS", "LEARN_SKILLS", "BUILD_PROJECTS", "FIND_INTERNSHIP",
        "PREPARE_PLACEMENTS", "HIGHER_STUDIES", "NOT_SURE");
    private static String readNextGoal(String value) {
        return value != null && NEXT_GOALS.contains(value) ? value : null;
    }
    private static void applyGoal(StudentProfile profile, StudentProfileRequest request) {
        // Omitted/null from older clients retains preference. Explicit empty clears it.
        if (request.getNextGoal() != null) profile.setNextGoal(readNextGoal(request.getNextGoal()));
        String role = request.getDreamRole() == null ? "" : request.getDreamRole().trim();
        boolean exploring = Boolean.TRUE.equals(request.getExploring()) || role.isBlank();
        profile.setExploring(exploring);
        profile.setDreamRole(exploring ? null : role);
        if (request.getInterests() != null)
            profile.setInterests(request.getInterests().stream().map(String::trim).filter(s -> !s.isEmpty()).distinct().toList());
        // 0 means no available time, not unknown. Missing preference retains older value.
        if (request.getWeeklyHours() != null || request.getExploring() != null) profile.setWeeklyHours(request.getWeeklyHours());
    }

    private static void validateProfile(StudentProfileRequest request) {
        if (request.getNextGoal() != null && !request.getNextGoal().isEmpty() && !NEXT_GOALS.contains(request.getNextGoal()))
            throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.BAD_REQUEST, "Choose a supported next goal or leave it blank");
        for (String value : new String[] {request.getFullName(), request.getPhoneNumber(), request.getCollegeName(), request.getDegree(), request.getBranch(), request.getCurrentYear(), request.getDreamRole()}) {
            if (value != null && value.length() > 150) throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.BAD_REQUEST, "A profile field is too long");
        }
        if (request.getFullName() == null || request.getFullName().isBlank()) throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.BAD_REQUEST, "Full name is required");
        if (request.getSkills() != null && (request.getSkills().size() > 80 || request.getSkills().stream().anyMatch(s -> s == null || s.length() > 80))) throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.BAD_REQUEST, "Too many skills or a skill is too long");
        Integer year = request.getGraduationYear();
        if (year != null && (year < 1900 || year > 2100)) throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.BAD_REQUEST, "Graduation year is invalid");
        if (request.getInterests() != null && (request.getInterests().size() > 12 || request.getInterests().stream().anyMatch(x -> x == null || x.length() > 80)))
            throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.BAD_REQUEST, "Use up to 12 interests of up to 80 characters each");
        if (request.getWeeklyHours() != null && (request.getWeeklyHours() < 0 || request.getWeeklyHours() > 40))
            throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.BAD_REQUEST, "Weekly availability must be 0–40 hours");
        normalizeStudentId(request.getStudentId());
        normalizeOptionalPhone(request.getPhoneNumber());
    }
    private static String normalizeStudentId(String id) {
        if (id == null || id.isBlank()) return null;
        String value = id.trim();
        if (value.length() > 40 || !value.matches("[a-zA-Z0-9._/-]+"))
            throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.BAD_REQUEST, "Student ID must be 1–40 letters, digits or . _ / -");
        return value;
    }
    private static String normalizeOptionalPhone(String phone) {
        if (phone == null || phone.isBlank()) return null;
        String value=phone.strip();
        if (value.length()>32 || !value.matches("[0-9+(). /-]+"))
            throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.BAD_REQUEST,"Optional phone number is invalid");
        return value;
    }
    private StudentProfileResponse mapToResponse(
            StudentProfile profile
    ) {

        return StudentProfileResponse
                .builder()
                .email(
                        profile.getEmail()
                )
                .fullName(
                        profile.getFullName()
                )
                .phoneNumber(
                        profile.getPhoneNumber()
                )
                .collegeName(
                        profile.getCollegeName()
                )
                .studentId(profile.getStudentId())
                .degree(
                        profile.getDegree()
                )
                .branch(
                        profile.getBranch()
                )
                .currentYear(
                        normalizeYearup(profile.getCurrentYear())
                )
                .graduationYear(
                        profile.getGraduationYear()
                )
                .dreamRole(
                        profile.getDreamRole()
                )
                .exploring(Boolean.TRUE.equals(profile.getExploring()) || profile.getDreamRole() == null || profile.getDreamRole().isBlank())
                .nextGoal(readNextGoal(profile.getNextGoal()))
                .interests(profile.getInterests() == null ? java.util.List.of() : profile.getInterests())
                .weeklyHours(profile.getWeeklyHours())
                .skills(
                        profile.getSkills()
                )
                .careerReadiness(
                        profile.getCareerReadiness()
                )
                .currentStage(
                        profile.getCurrentStage()
                )
.hasResume(
        OwnedStudentRecords.hasResume(resumeRepository,profile.getEmail())
)

                .skillGapCompleted(
        profile.getSkillGapCompleted()
)

.roadmapCompleted(
        profile.getRoadmapCompleted()
)

.resumeAnalysisCompleted(
        false
)

.interviewCompleted(
        profile.getInterviewCompleted()
)

.applicationsStarted(
        profile.getApplicationsStarted()
)


                .build();
    }
}