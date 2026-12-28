package com.careeros.careeros_backend.service;

import com.careeros.careeros_backend.model.StudentProfile;
import com.careeros.careeros_backend.repository.StudentProfileRepository;
import com.careeros.careeros_backend.security.OwnerScope;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import tools.jackson.databind.SerializationFeature;
import tools.jackson.databind.json.JsonMapper;

/** Private local change indicator, not validation of plan content.
 * Hashes only relevant saved profile preferences and bounded project/application
 * status/deadline/round metadata. No raw profile/record snapshot is retained.
 * Roadmap/interview-only progress, employer decisions and external data are
 * not asserted to be covered. */
@Service @RequiredArgsConstructor
public class GuidedPlanContext {
    private final StudentProfileRepository profiles;
    private final LocalPortfolioService portfolio;
    private final ApplicationService applications;
    private static final JsonMapper JSON=JsonMapper.builder().enable(SerializationFeature.ORDER_MAP_ENTRIES_BY_KEYS).build();
    private static String bound(String input){if(input!=null&&input.length()>300)throw new IllegalArgumentException();return input==null?"":input.strip();}
    private static List<String> tags(List<String> values){
        if(values==null)return List.of();if(values.size()>100)throw new IllegalArgumentException();
        return values.stream().map(GuidedPlanContext::bound).distinct().sorted().toList();
    }
    private static Map<String,Object> profile(StudentProfile p){
        if(p==null)return Map.of("profileRecorded",false);
        Map<String,Object> out=new TreeMap<>();out.put("profileRecorded",true);out.put("stage",bound(p.getCurrentYear()));out.put("branch",bound(p.getBranch()));
        out.put("graduationYear",p.getGraduationYear());out.put("role",Boolean.TRUE.equals(p.getExploring())?"":bound(p.getDreamRole()));out.put("exploring",p.getExploring());
        out.put("goal",bound(p.getNextGoal()));out.put("weeklyHours",p.getWeeklyHours());out.put("skills",tags(p.getSkills()));out.put("interests",tags(p.getInterests()));out.put("profileResumeFlag",p.getHasResume());return out;
    }
    String current(OwnerScope.Identity owner){
        try{
            var p=OwnedStudentRecords.profile(profiles,owner.email()).orElse(null);
            var projects=portfolio.list(owner.email());var apps=applications.getApplications(owner.email());
            if(projects==null||apps==null||projects.size()>500||apps.size()>500)throw new IllegalArgumentException();
            // Identities are local hash inputs only (to detect changed rows);
            // no names, descriptions, company, links, notes, private PDF.
            var projectState=projects.stream().map(x->List.of(bound(x.id()),bound(x.status()))).sorted(Comparator.comparing(x->x.get(0))).toList();
            var appState=new ArrayList<Map<String,Object>>();
            for(var app:apps){
                Map<String,Object> row=new TreeMap<>();row.put("id",bound(app.getId()));row.put("status",bound(app.getStatus()));row.put("archived",Boolean.TRUE.equals(app.getArchived()));row.put("deadline",Objects.toString(app.getDeadline(),""));
                if(app.getRounds()!=null){
                    if(app.getRounds().size()>20)throw new IllegalArgumentException();
                    row.put("rounds",app.getRounds().stream().map(r->List.of(bound(r.id()),bound(r.status()),Objects.toString(r.date(),""))).sorted(Comparator.comparing(x->x.get(0))).toList());
                }
                appState.add(row);
            }
            appState.sort(Comparator.comparing(x->x.get("id").toString()));
            return AiCopilotProtocol.sha("guided-context-v1\n"+JSON.writeValueAsString(Map.of("profile",profile(p),"projects",projectState,"applications",appState)));
        }catch(RuntimeException unavailable){return null;}
    }
}
