package com.careeros.careeros_backend.service;

import com.careeros.careeros_backend.model.StudentProfile;
import com.careeros.careeros_backend.security.AccountAccess;
import com.careeros.careeros_backend.skillgap.RoleSkillRubric;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.*;
import org.springframework.stereotype.Service;
import java.util.List;

/** Owner-scoped retirement of old generated artifacts. All writers to these
 * legacy collections remain release-gated. No shared caches or user-created
 * portfolio/application records are affected. */
@Service
public class ResumePrivacyLifecycle {
    static final List<String> RETIRED = List.of("resume_analysis","resume_refinements","ats_analysis","career_insights","roadmaps");
    private final MongoTemplate mongo;
    public ResumePrivacyLifecycle(MongoTemplate mongo){this.mongo=mongo;}

    private static Criteria owner(String email){
        if(email==null||email.isBlank()||!email.equals(AccountAccess.normalize(email)))
            throw new IllegalArgumentException("A normalized private owner is required");
        return Criteria.where("email").is(email);
    }

    /** Run only after a replacement PDF has been validated, or an explicit deletion.
     * Never remove the current declared-skill rubric result or tracked roadmap progress. */
    public void clearRetiredArtifacts(String email){
        for(String collection:RETIRED){
            if(!mongo.remove(Query.query(owner(email)),collection).wasAcknowledged())
                throw new IllegalStateException("Private cleanup could not be confirmed");
        }
        // Only the explicitly reviewed declared-skills rubric is known not to use a PDF.
        // Null/unknown/legacy rubric metadata is treated as retired generated evidence.
        Criteria old=new Criteria().orOperator(
            Criteria.where("resumeConsidered").ne(false),
            Criteria.where("rubricVersion").ne(RoleSkillRubric.VERSION));
        if(!mongo.remove(Query.query(new Criteria().andOperator(owner(email),old)),"skill_gap_analysis").wasAcknowledged())
            throw new IllegalStateException("Private cleanup could not be confirmed");
    }

    /** Atomic narrow update, not a whole-profile replacement that can lose unrelated edits. */
    public void syncProfileFlags(String email,boolean present){
        if(!mongo.updateFirst(Query.query(owner(email)),
            new Update().set("hasResume",present).set("resumeAnalysisCompleted",false),StudentProfile.class).wasAcknowledged())
            throw new IllegalStateException("Private profile update could not be confirmed");
    }
}
