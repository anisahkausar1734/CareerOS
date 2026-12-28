package com.careeros.careeros_backend.service;

import com.careeros.careeros_backend.dto.*;
import com.careeros.careeros_backend.model.StudentProfile;
import com.careeros.careeros_backend.repository.StudentProfileRepository;
import com.careeros.careeros_backend.skillgap.RoleSkillRubric;
import org.springframework.stereotype.Service;

import java.util.*;

/** Personalization never leaves the local process or modifies shared listing cache. */
@Service
public class LocalOpportunityService {
    private final JSearchJobProvider provider;
    private final StudentProfileRepository profiles;
    public LocalOpportunityService(JSearchJobProvider provider,StudentProfileRepository profiles){this.provider=provider;this.profiles=profiles;}
    public record Context(boolean configured,String provider,String suggestedRole,List<String> roles,List<String> cities,
                          int declaredSkillCount,boolean hasProfile,boolean recognizedRole,int dailyAttemptCap,int providerMonthlyCap,int localCycleAttemptCap) {
        public Context(boolean configured,String provider,String suggestedRole,List<String> roles,List<String> cities,int declaredSkillCount,boolean hasProfile,boolean recognizedRole,int dailyAttemptCap,int providerMonthlyCap){
            this(configured,provider,suggestedRole,roles,cities,declaredSkillCount,hasProfile,recognizedRole,dailyAttemptCap,providerMonthlyCap,180);
        }
    }
    public Context context(String email) {
        StudentProfile p=OwnedStudentRecords.profile(profiles,email).orElse(null);
        return new Context(provider.isConfigured(),"JSearch (OpenWeb Ninja)",
            OpportunityCatalog.suggestedRole(p==null?null:p.getDreamRole()),OpportunityCatalog.ROLES,OpportunityCatalog.CITIES,
            p==null||p.getSkills()==null?0:p.getSkills().size(),p!=null,OpportunityCatalog.recognizedRole(p==null?null:p.getDreamRole()).isPresent(),provider.dailyAttemptCap(),200,provider.localCycleAttemptCap());
    }
    public JobRecommendationResponse search(String email,JobSearchRequest input,boolean internship) {
        // No identity or declared skills travel through input or provider.
        StudentProfile p=OwnedStudentRecords.profile(profiles,email).orElse(null);
        var result=provider.searchDetailed(input,internship);
        List<JobListing> jobs=rank(result.jobs(),p);
        return JobRecommendationResponse.builder().targetRole(input.getRole()).jobs(jobs)
            .source("JSearch (OpenWeb Ninja)").cacheHit(result.cacheHit()).fetchedAt(result.fetchedAt().toString())
            .expiresAt(result.expiresAt().toString())
            .personalization("Local ordering: explicit title keywords matching your recognized career role, then declared skill terms found in the title. Not requirements, eligibility, a match score or hiring probability.").build();
    }
    static List<JobListing> rank(List<JobListing> input,StudentProfile profile) {
        String role=profile==null?"":OpportunityCatalog.recognizedRole(profile.getDreamRole()).orElse("");
        List<String> keywords=Arrays.stream(role.toLowerCase(Locale.ROOT).split("[^a-z0-9]+"))
            .filter(t->t.length()>1&&!Set.of("engineer","developer","scientist","analyst").contains(t)).distinct().toList();
        Set<String> knownSkills=new TreeSet<>();
        if(profile!=null&&profile.getSkills()!=null) for(String skill:profile.getSkills())
            if(RoleSkillRubric.isKnownSkill(skill)) knownSkills.add(RoleSkillRubric.canonicalSkill(skill));
        List<JobListing> copy=new ArrayList<>();
        for(JobListing j:input) {
            String title=RoleSkillRubric.key(j.getTitle());
            List<String> roles=keywords.stream().filter(t->RoleSkillRubric.mentioned(title,t)).toList();
            List<String> skills=knownSkills.stream().filter(t->RoleSkillRubric.mentioned(title,t)).toList();
            copy.add(JobListing.builder().id(j.getId()).source(j.getSource()).publisher(j.getPublisher()).title(j.getTitle())
                .company(j.getCompany()).location(j.getLocation()).applyLink(j.getApplyLink()).description(j.getDescription())
                .providerDescription(j.getProviderDescription()).providerDescriptionTruncated(j.getProviderDescriptionTruncated())
                .employmentType(j.getEmploymentType()).postedAt(j.getPostedAt()).remote(j.getRemote())
                .roleTerms(roles).declaredSkillTerms(skills).build());
        }
        copy.sort(Comparator.<JobListing>comparingInt(j->j.getRoleTerms().size()).reversed()
            .thenComparing(Comparator.comparingInt((JobListing j)->j.getDeclaredSkillTerms().size()).reversed()));
        return List.copyOf(copy);
    }
}
