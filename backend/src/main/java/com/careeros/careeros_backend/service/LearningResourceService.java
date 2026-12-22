package com.careeros.careeros_backend.service;

import com.careeros.careeros_backend.dto.LearningResourceResponse;
import com.careeros.careeros_backend.dto.LearningResourceResponse.Card;
import com.careeros.careeros_backend.skillgap.RoleSkillRubric;
import org.springframework.stereotype.Service;
import java.util.*;

/** Current account's local roadmap, not legacy AI scores, resume content or external APIs. */
@Service
public class LearningResourceService {
    private final LocalRoadmapService roadmap;
    public LearningResourceService(LocalRoadmapService roadmap){this.roadmap=roadmap;}
    public LearningResourceResponse getResources(String email) {
        return build(roadmap.get(email));
    }
    static LearningResourceResponse build(LocalRoadmapService.Plan plan){
        List<Card> cards=new ArrayList<>();
        if("READY".equals(plan.status())){
            Set<String> activeTopics=new HashSet<>();
            boolean next=false;
            for(var m:plan.milestones()){
                String topic=m.title().startsWith("Practice ")?m.title().substring(9):m.title();
                if(!LearningResourceCatalog.known(topic))continue;
                activeTopics.add(topic);
                String state=m.completed()?"CHECKED":next?"UPCOMING":"NEXT";
                if(!m.completed())next=true;
                cards.add(card(m.title(),topic,m.category(),state,m.phase(),m.description()));
            }
            // Keep roadmap order for pending cards; completed cards are review, not completed skills.
            cards.sort(Comparator.comparingInt(c->"CHECKED".equals(c.state())?1:0));
            RoleSkillRubric.resolve(plan.targetRole()).ifPresent(role->{
                java.util.stream.Stream.concat(role.foundation().stream(),role.later().stream())
                    .filter(r->!activeTopics.contains(r.label()))
                    .forEach(r->cards.add(card("Review "+r.label(),r.label(),"review","DECLARED",null,
                        "Practice with a small example. Your declaration is not independently verified.")));
            });
        }else{
            Optional<RoleSkillRubric.Role> role=RoleSkillRubric.resolve(plan.targetRole());
            if(role.isPresent()){
                role.get().foundation().forEach(r->cards.add(card("Practice "+r.label(),r.label(),"foundation","STARTER",null,
                    "Study the fundamentals and build a small example. Finish your profile to personalize the roadmap.")));
            } else {
                for(String topic:List.of("Git","Python","DSA"))
                    cards.add(card("Practice "+topic,topic,"foundation","STARTER",null,
                        "Try a beginner example. Complete your profile to see role-specific resources."));
            }
        }
        return LearningResourceResponse.builder().targetRole(RoleSkillRubric.resolve(plan.targetRole()).map(RoleSkillRubric.Role::label).orElse(""))
            .status(plan.status()).message("READY".equals(plan.status())?
                "Suggestions follow current roadmap gaps and self-reported progress. Declared coverage is for review, not proof of proficiency.":
                "Starter resources are available even without a complete supported profile. "+plan.message())
            .nextAction(plan.nextAction()).supportedRoles(plan.supportedRoles()).cards(List.copyOf(cards))
            .resources(cards.stream().map(Card::title).toList()).build();
    }
    private static Card card(String title,String topic,String category,String state,Integer phase,String practice) {
        return new Card(title,topic,category,state,phase,practice,LearningResourceCatalog.documentation(topic),LearningResourceCatalog.youtubeSearch(topic));
    }
}
