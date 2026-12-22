package com.careeros.careeros_backend.service;

import com.careeros.careeros_backend.skillgap.RoleSkillRubric;
import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
class LearningResourceServiceTest {
    @Test void allReviewedRoleRequirementsHaveBoundedGenericYoutubeLinks(){
        for(String role:RoleSkillRubric.supportedRoles()){
            var rubric=RoleSkillRubric.resolve(role).orElseThrow();
            for(var r:java.util.stream.Stream.concat(rubric.foundation().stream(),rubric.later().stream()).toList()){
                assertTrue(LearningResourceCatalog.known(r.label()));
                assertTrue(LearningResourceCatalog.youtubeSearch(r.label()).startsWith("https://www.youtube.com/results?search_query="));
                for(var link:LearningResourceCatalog.documentation(r.label()))assertTrue(link.url().startsWith("https://"));
            }
        }
        assertNull(LearningResourceCatalog.youtubeSearch("private student email@example.test"));
        assertTrue(LearningResourceCatalog.documentation("unreviewed name").isEmpty());
    }
    @Test void currentPlanPrioritizesPendingAndIncludesProjectReview(){
        var steps=List.of(new LocalRoadmapService.Milestone("a",1,"foundation","Practice Git","Practice branching",true),
            new LocalRoadmapService.Milestone("b",2,"foundation","Practice Statistics","Practice a dataset",false),
            new LocalRoadmapService.Milestone("c",3,"project",LearningResourceCatalog.PROJECT,"Build a small project",false),
            new LocalRoadmapService.Milestone("d",4,"review",LearningResourceCatalog.REVIEW,"Review evidence",false));
        var plan=new LocalRoadmapService.Plan("READY","ok","AI/ML Engineer","version","token",30,steps,25,1,"Practice Statistics",List.of(),List.of(),RoleSkillRubric.supportedRoles());
        var report=LearningResourceService.build(plan);
        assertEquals("Statistics",report.getCards().get(0).topic());
        assertEquals("NEXT",report.getCards().get(0).state());
        assertEquals("CHECKED",report.getCards().stream().filter(c->c.topic().equals("Git")).findFirst().orElseThrow().state());
        assertTrue(report.getCards().stream().anyMatch(c->c.topic().equals(LearningResourceCatalog.PROJECT)));
        assertTrue(report.getCards().stream().anyMatch(c->c.topic().equals(LearningResourceCatalog.REVIEW)));
        assertTrue(report.getCards().stream().anyMatch(c->c.state().equals("DECLARED")&&c.topic().equals("Python")));
    }
    @Test void unsupportedRoleUsesGenericResourcesWithoutEchoingName(){
        var plan=new LocalRoadmapService.Plan("UNSUPPORTED_ROLE","Choose a supported role","private name","v",null,null,List.of(),null,0,null,List.of(),List.of(),RoleSkillRubric.supportedRoles());
        var report=LearningResourceService.build(plan);
        assertEquals("",report.getTargetRole());assertEquals("STARTER",report.getCards().get(0).state());
        assertFalse(report.toString().contains("private name"));
    }
}
