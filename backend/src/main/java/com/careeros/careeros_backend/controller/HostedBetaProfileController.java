package com.careeros.careeros_backend.controller;

import com.careeros.careeros_backend.config.HostedBetaPolicy;
import com.careeros.careeros_backend.dto.*;
import com.careeros.careeros_backend.security.*;
import com.careeros.careeros_backend.service.StudentProfileService;
import org.springframework.core.env.Environment;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import java.util.List;

/** Same reviewed private profile service, but a data-minimized own-only route.
 * The email is never a URL or client body parameter. */
@RestController @RequestMapping("/api/beta/profile")
public class HostedBetaProfileController {
    private final HostedBetaPolicy beta;
    private final StudentProfileService service;
    public HostedBetaProfileController(Environment env,StudentProfileService service){beta=HostedBetaPolicy.from(env);this.service=service;}
    public record View(String fullName,String degree,String branch,String currentYear,Integer graduationYear,String dreamRole,Boolean exploring,String nextGoal,List<String> nextGoals,Integer weeklyHours,List<String> skills){}
    private String owner(){
        String email=AccountAccess.currentEmail();
        if(!beta.permitsAddress(email))throw new ResponseStatusException(HttpStatus.FORBIDDEN,"Invite-only beta unavailable");
        OwnerScope.require(email);return email;
    }
    @GetMapping public ResponseEntity<View> getOwn(){return response(service.getProfile(owner()));}
    @PostMapping public ResponseEntity<View> saveOwn(@RequestBody StudentProfileRequest request){String email=owner();minimal(request);request.setEmail(email);return response(service.saveProfile(request));}
    @PutMapping public ResponseEntity<View> editOwn(@RequestBody StudentProfileRequest request){String email=owner();minimal(request);request.setEmail(email);return response(service.updateProfile(email,request));}
    private static void minimal(StudentProfileRequest r){
        if(r==null||r.getEmail()!=null||r.getPhoneNumber()!=null||r.getCollegeName()!=null||r.getStudentId()!=null||r.getInterests()!=null||r.getHasResume()!=null)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Only the beta profile fields are accepted");
    }
    private static ResponseEntity<View> response(StudentProfileResponse p){
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(new View(p.getFullName(),p.getDegree(),p.getBranch(),p.getCurrentYear(),p.getGraduationYear(),p.getDreamRole(),p.getExploring(),p.getNextGoal(),p.getNextGoals(),p.getWeeklyHours(),p.getSkills()));
    }
}
