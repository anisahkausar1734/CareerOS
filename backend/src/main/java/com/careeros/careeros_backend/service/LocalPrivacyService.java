package com.careeros.careeros_backend.service;

import com.careeros.careeros_backend.model.User;
import com.careeros.careeros_backend.config.SyntheticErasurePolicy;
import com.careeros.careeros_backend.security.AccountAccess;
import com.careeros.careeros_backend.security.OwnerScope;
import org.bson.types.ObjectId;
import com.careeros.careeros_backend.repository.UserRepository;
import com.careeros.careeros_backend.security.LocalPrivacySerialGate;
import org.bson.Document;
import org.springframework.beans.factory.annotation.Value;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.*;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import java.nio.charset.StandardCharsets;
import java.util.*;

@Service
public class LocalPrivacyService {
    private static final Logger LOG=LoggerFactory.getLogger(LocalPrivacyService.class);
    static final List<String> OWNED=List.of("student_profiles","resumes","resume_portfolio","resume_builder_drafts","resume_analysis","resume_refinements","ats_analysis","skill_gap_analysis","roadmaps","local_roadmap_completions","career_insights","projects","applications","interview_sessions","interview_practice_sessions","career_ai_copilot_results","career_ai_conversations","career_guided_plans","career_progress_snapshots","career_explorer_saved","professional_records","help_feedback_logs","career_notification_state","account_tokens");
    // Deliberate per-collection field allowlist; never serialize raw legacy objects, credentials, PDF bytes, tokens or provider payloads.
    static final Map<String,List<String>> FIELDS=Map.ofEntries(
        Map.entry("users",List.of("email","fullName","college","branch","graduationYear","targetRole","skills","interests","githubUrl","linkedinUrl","portfolioUrl","currentYear","targetDomain","dreamCompany","isEmailVerified","createdAt","updatedAt")),
        Map.entry("student_profiles",List.of("email","fullName","phoneNumber","collegeName","studentId","degree","branch","currentYear","graduationYear","dreamRole","skills","interests","weeklyHours","exploring","nextGoal","nextGoals")),
        Map.entry("resumes",List.of("resumeFileName","uploadedAt","resumeText","pageCount","pagesWithUsableText")),
        Map.entry("resume_portfolio",List.of("recordId","label","fileName","uploadedAt","resumeText","pageCount","pagesWithUsableText","kind","refinementTemplate","refinementFontFamily","refinementBodySize","refinementHeading","refinementRevision","refinementUpdatedAt")),
        Map.entry("resume_builder_drafts",List.of("draftId","revision","updatedAt","draftJson")),
        Map.entry("resume_analysis",List.of("resumeScore","atsScore","executiveSummary","overallVerdict","topStrengths","resumeGaps","keyInsights","analyzedAt")),
        Map.entry("resume_refinements",List.of("companyName","jobDescription","customPrompt","summary","refinedResume","createdAt")),
        Map.entry("ats_analysis",List.of("atsScore","detectedKeywords","missingKeywords","missingSections","atsRisks","quickWins","analyzedAt")),
        Map.entry("skill_gap_analysis",List.of("targetRole","currentSkills","skillMatchPercentage","readinessScore","missingSkills","prioritySkills","recommendedProjects","generatedAt")),
        Map.entry("roadmaps",List.of("email")), // legacy raw generated JSON omitted
        Map.entry("local_roadmap_completions",List.of("targetRole","milestoneId")),
        Map.entry("career_insights",List.of("createdAt")), // intentionally omit legacy raw generated JSON
        Map.entry("projects",List.of("projectName","description","techStack","githubUrl","liveUrl","portfolioStatus","createdAt","updatedAt","individualContribution","achievements","completedImprovements","reviewedRepositoryUrl","publicReviewedAt","publicPrimaryLanguage","publicTreeStatus","publicStackSignals","publicObserved","publicMissing","publicUnassessed","publicManifestStatus","publicManifestFiles","publicDependencySignals","publicFileIndicators","publicSourceStatus","publicSourceCandidates","publicSourceImplementationCount","publicSourceTestCount","publicSourceSampleKinds","publicSourceIndicators","publicArchiveCoverage","previousPublicReview")),
        Map.entry("applications",List.of("company","role","status","applicationDate","notes","listingUrl","listingId","savedDate","updatedDate","opportunityType","priority","deadline","location","source","archived","revision","statusHistory","tasks","rounds","offer","selectedResume","submittedResume","requirements","opportunityDetails","contacts","communications","roundReflections","offerDetails","tags","pinned","reminderLeadDays")),
        Map.entry("help_feedback_logs",List.of("entriesJson")),
        Map.entry("career_notification_state",List.of("preferences","markers")),
        Map.entry("professional_records",List.of("entries")),
        Map.entry("career_explorer_saved",List.of("entries","preferences")),
        Map.entry("career_progress_snapshots",List.of("snapshots")),
        Map.entry("career_guided_plans",List.of("plans")),
        Map.entry("career_ai_conversations",List.of("threads")),
        Map.entry("career_ai_copilot_results",List.of("resultId","model","promptVersion","feature","language","status","generatedAt","updatedAt","answer","hidden")),
        Map.entry("interview_practice_sessions",List.of("sessionId","revision","createdAt","updatedAt","completedAt","sessionJson")),
        Map.entry("interview_sessions",List.of("company","role","interviewType","questionCount","createdAt","endedAt","finalScore","finalRecommendation","finalStrengths","finalImprovements"))
    );
    static final Set<String> FULL_PRIVATE=Set.of("users","student_profiles","resumes","resume_portfolio","resume_builder_drafts","skill_gap_analysis","local_roadmap_completions","projects","applications","interview_practice_sessions","career_guided_plans","career_progress_snapshots","career_explorer_saved","professional_records","help_feedback_logs","career_notification_state","beta_owned_creation_limits","career_ai_copilot_results");
    private static final List<String> FULL_CONSENT=List.of("betaPrivacyVersion","betaAdultAcceptedAt","betaConsentAt","betaSignupAttestedAt");
    private final MongoTemplate mongo;
    private final UserRepository users;
    private final PasswordEncoder passwords;
    private final boolean enabled;
    public LocalPrivacyService(MongoTemplate mongo,UserRepository users,PasswordEncoder passwords,@Value("${careeros.privacy.single-instance-erase:false}") boolean enabled){
        this.mongo=mongo;this.users=users;this.passwords=passwords;this.enabled=enabled;
    }
    private static Query own(String email){return Query.query(Criteria.where("email").is(email));}
    public Map<String,Object> exportBeta(String email){return HostedBetaDataLifecycle.export(mongo,OwnerScope.require(email));}
    public Map<String,Object> export(String email){return export(email,false);}
    public Map<String,Object> exportFull(String email){return export(email,true);}
    private Map<String,Object> export(String email,boolean full){
        var owner=OwnerScope.require(email);
        if(full&&owner.legacyUnboundAllowed())throw fullUnavailable();
        Map<String,Object> result=new LinkedHashMap<>();
        long outputChars=0;
        // Confirm this exact user incarnation before reading any child collection.
        List<Map.Entry<String,List<String>>> entries=new ArrayList<>(FIELDS.entrySet());
        if(full)entries.add(Map.entry("beta_owned_creation_limits",List.of("resource","count")));
        entries.sort(Comparator.comparingInt(e->"users".equals(e.getKey())?0:1));
        for(var entry:entries){
            if(full&&!FULL_PRIVATE.contains(entry.getKey()))continue;
            boolean account="users".equals(entry.getKey());
            List<String> fields=new ArrayList<>(entry.getValue());
            if(full&&account)fields.addAll(FULL_CONSENT);
            if(full&&entry.getKey().equals("student_profiles"))fields.addAll(List.of("hasResume","latestMissingSkills","latestPrioritySkills","skillGapCompleted","roadmapCompleted","resumeAnalysisCompleted","interviewCompleted","applicationsStarted"));
            if(full&&entry.getKey().equals("users"))fields.add("lastLoginAt");
            Object storedId=ObjectId.isValid(owner.accountId())?new ObjectId(owner.accountId()):owner.accountId();
            Query q=Query.query(account?Criteria.where("_id").is(storedId).and("email").is(owner.email()):(full||Set.of("resume_portfolio","resume_builder_drafts","interview_practice_sessions","career_ai_copilot_results","career_ai_conversations","career_guided_plans","career_progress_snapshots","career_explorer_saved","professional_records","help_feedback_logs","career_notification_state").contains(entry.getKey()))?Criteria.where("email").is(owner.email()).and("ownerAccountId").is(owner.accountId()):OwnedStudentRecords.criteria(owner)).limit(501);
            q.fields().include("email");fields.forEach(q.fields()::include);
            if(account)q.fields().include("_id").include("authVersion").include("isActive").include("ownershipSchema");
            else q.fields().exclude("_id").include("ownerAccountId");
            if(full&&account)q.fields().include("deletionPending");
            List<Map<String,Object>> sanitized=new ArrayList<>();
            q.cursorBatchSize(5);
            try(var rows=mongo.stream(q,Document.class,entry.getKey())){
                var iterator=rows.iterator();
                while(iterator.hasNext()){
                    if(sanitized.size()>=500)throw tooLarge();
                    Document row=iterator.next();
                    // Never expose owner IDs or security metadata; verify scope before projection.
                    if(!owner.email().equals(row.get("email"))||!(account?accountRow(owner,row):childRow(owner,row))||
                        (Set.of("resume_portfolio","resume_builder_drafts","interview_practice_sessions","career_ai_copilot_results","career_ai_conversations","career_guided_plans","career_progress_snapshots","career_explorer_saved","professional_records","help_feedback_logs","career_notification_state").contains(entry.getKey())&&!owner.accountId().equals(row.get("ownerAccountId"))))
                        throw new ResponseStatusException(HttpStatus.CONFLICT,"Private export ownership could not be confirmed");
                    if(full&&!(account?validFullConsent(row):owner.accountId().equals(row.get("ownerAccountId"))))throw fullUnavailable();
                    if(entry.getKey().equals("career_ai_copilot_results")&&(Boolean.TRUE.equals(row.get("hidden"))||row.get("answer")==null))continue;
                    if(entry.getKey().equals("professional_records")&&row.get("entries") instanceof List<?> records&&records.isEmpty())continue;
                    if(entry.getKey().equals("help_feedback_logs")&&HelpFeedbackData.decode(row.get("entriesJson")).isEmpty())continue;
                    if(entry.getKey().equals("career_explorer_saved")&&row.get("entries") instanceof List<?> es&&es.isEmpty()&&row.get("preferences") instanceof List<?> ps&&ps.isEmpty())continue;
                    Map<String,Object> safe=new LinkedHashMap<>();
                    for(String field:fields){
                        Object v=row.get(field);
                        if(entry.getKey().equals("applications")&&Set.of("statusHistory","tasks","rounds","offer").contains(field)){
                            Object nested=ApplicationLifecycle.exportNested(field,v);if(nested!=null)safe.put(field,nested);
                        }
                        else if(entry.getKey().equals("applications")&&Set.of("tags","pinned","reminderLeadDays").contains(field)){
                            Object value=ApplicationLifecycle.exportOrganization(field,v);if(value!=null)safe.put(field,value);
                        }
                        else if(entry.getKey().equals("applications")&&ApplicationAdvancedDetails.FIELDS.contains(field)){
                            Object nested=ApplicationAdvancedDetails.export(field,v);if(nested!=null)safe.put(field,nested);
                        }
                        else if(entry.getKey().equals("applications")&&Set.of("selectedResume","submittedResume").contains(field)){
                            Object reference=ApplicationResumeAssociationService.exportReference(v);if(reference!=null)safe.put(field,reference);
                        }
                        else if(entry.getKey().equals("applications")&&field.equals("requirements")){
                            if(v instanceof String requirements)try{String normalized=ApplicationLifecycle.multiline(requirements,5000);if(normalized!=null)safe.put(field,normalized);}catch(ResponseStatusException invalid){}
                        }
                        else if(entry.getKey().equals("help_feedback_logs")&&field.equals("entriesJson")){
                            var records=HelpFeedbackData.decode(v);safe.put("entries",records);outputChars+=HelpFeedbackData.encode(records).length();
                        }
                        else if(entry.getKey().equals("career_notification_state")&&field.equals("preferences"))safe.put(field,NotificationData.exportPreferences(v));
                        else if(entry.getKey().equals("career_notification_state")&&field.equals("markers"))safe.put(field,NotificationData.exportMarkers(v));
                        else if(entry.getKey().equals("professional_records")&&field.equals("entries")){
                            var records=ProfessionalRecordsData.exportEntries(v);safe.put(field,records);
                            for(var record:records)outputChars+=record.title().length()+record.issuer().length()+record.credentialId().length()+record.description().length()+(record.verificationUrl()==null?0:record.verificationUrl().length())+record.skills().stream().mapToInt(String::length).sum();
                        }
                        else if(entry.getKey().equals("career_explorer_saved")&&field.equals("entries")){
                            var explorerEntries=CareerExplorerData.exportEntries(v);safe.put(field,explorerEntries);
                            for(var item:explorerEntries)outputChars+=item.reflection().length();
                        }
                        else if(entry.getKey().equals("career_explorer_saved")&&field.equals("preferences")){
                            safe.put(field,CareerExplorerData.exportPreferences(v));
                        }
                        else if(entry.getKey().equals("career_progress_snapshots")&&field.equals("snapshots")){
                            var snapshots=LocalProgressObservationService.exportSnapshots(v);safe.put(field,snapshots);
                            for(var snapshot:snapshots)outputChars+=CareerProgressMetrics.encode((CareerProgressMetrics.Observation)snapshot.get("observation")).length();
                        }
                        else if(entry.getKey().equals("career_guided_plans")&&field.equals("plans")){
                            var plans=GuidedPlanService.exportPlans(v);safe.put(field,plans);
                            for(var plan:plans)outputChars+=GuidedPlanData.encode((GuidedPlanData.Plan)plan.get("plan")).length();
                        }
                        else if(entry.getKey().equals("career_ai_conversations")&&field.equals("threads")){
                            safe.put(field,AiThreadService.exportThreads(v));
                        }
                        else if(entry.getKey().equals("career_ai_copilot_results")&&field.equals("answer")){
                            Object answer=CentralAiService.exportAnswer(v);if(answer!=null)safe.put(field,answer);
                        }
                        else if(entry.getKey().equals("career_ai_copilot_results")&&field.equals("hidden")){}
                        else if(entry.getKey().equals("interview_practice_sessions")&&field.equals("sessionJson")){
                            if(!(v instanceof String json))throw InterviewPracticeState.conflict();
                            safe.put("practice",InterviewPracticeState.exportData(json));outputChars+=json.length();
                        }
                        else if(entry.getKey().equals("resume_builder_drafts")&&field.equals("draftJson")){
                            if(!(v instanceof String json))throw ResumeBuilderDraft.unavailable();
                            safe.put("draft",ResumeBuilderDraft.decode(json));
                            outputChars+=json.length();
                        }
                        else if(entry.getKey().equals("resumes")&&field.equals("resumeFileName")||entry.getKey().equals("resume_portfolio")&&field.equals("fileName")){
                            if(v instanceof String name)safe.put(field,ResumeFileNames.safe(name));
                        }
                        else if(v instanceof String || v instanceof Number || v instanceof Boolean || v instanceof Date || v instanceof java.time.Instant) safe.put(field,v);
                        else if(v instanceof List<?> list && list.stream().allMatch(x->x instanceof String || x instanceof Number || x instanceof Boolean))safe.put(field,list);
                        else if(entry.getKey().equals("projects")&&v instanceof Document nested&&Set.of("publicArchiveCoverage","previousPublicReview").contains(field)){
                            Map<String,Object> aggregate=new LinkedHashMap<>();
                            for(String key:field.equals("publicArchiveCoverage")?List.of("commitSha","meaningfulImplementation","meaningfulTests","eligibleCandidates","readmeStatus","readmeSignals","readmeSections","scopeCoverage"):List.of("fetchedAt","commitSha","indicators","meaningfulImplementation","meaningfulTests")){
                                Object value=nested.get(key);
                                if(key.equals("readmeStatus")&&value instanceof String status&&PublicReadmeInspector.STATUSES.contains(status))aggregate.put(key,status);
                                else if(key.equals("readmeSignals")&&value instanceof List<?> flags&&flags.size()<=PublicReadmeInspector.SIGNALS.size()&&flags.stream().allMatch(x->x instanceof String label&&PublicReadmeInspector.SIGNALS.contains(label)))aggregate.put(key,flags);
                                else if(key.equals("readmeSections")&&value instanceof Number count&&count.intValue()>=0&&count.intValue()<=PublicReadmeInspector.SIGNALS.size())aggregate.put(key,count);
                                else if(key.equals("scopeCoverage")&&value instanceof Document scope){
                                    Map<String,Integer> counts=new LinkedHashMap<>();
                                    for(String name:List.of("totalRegularFiles","candidateSourceFiles","inspectedUniqueFiles","skippedDependencyVendor","skippedExcluded","skippedUnsupported","skippedEmpty","skippedOversize","skippedDuplicate","skippedCap","skippedMissing","skippedUnavailable")){
                                        Object count=scope.get(name);
                                        if(count instanceof Number number&&number.doubleValue()>=0&&number.doubleValue()<=5000&&number.doubleValue()==number.intValue())counts.put(name,number.intValue());
                                    }
                                    if(!counts.isEmpty())aggregate.put(key,counts);
                                }
                                else if(!key.startsWith("readme")&&!key.equals("scopeCoverage")&&(value instanceof String||value instanceof Number))aggregate.put(key,value);
                                else if(key.equals("indicators")&&value instanceof List<?> flags&&flags.size()<=50&&flags.stream().allMatch(x->x instanceof String))aggregate.put(key,flags);
                            }
                            safe.put(field,aggregate);
                        }
                    }
                    outputChars+=safe.toString().length()+512L;
                    if(outputChars>1_000_000)throw tooLarge();
                    sanitized.add(safe);
                }
            }
            if(account&&sanitized.size()!=1)throw new ResponseStatusException(HttpStatus.CONFLICT,"Verified account no longer available");
            result.put(entry.getKey(),sanitized);
        }
        if(full){
            Object id=ObjectId.isValid(owner.accountId())?new ObjectId(owner.accountId()):owner.accountId();
            Query fresh=Query.query(Criteria.where("_id").is(id).and("email").is(owner.email()).and("isActive").is(true).and("authVersion").is(owner.authVersion()).and("ownershipSchema").is(OwnerScope.CURRENT_SCHEMA).and("deletionPending").ne(true).and("isEmailVerified").is(true).and("betaPrivacyVersion").is("full-v1"));
            if(!mongo.exists(fresh,"users"))throw fullUnavailable();
            result.put("scope","Selected fields for this exact active full-invite account, with consent evidence. Saved private PDF files are separately downloadable. Not a complete backup: credentials, authentication tokens, private security identifiers, disabled legacy/external AI conversation records, shared caches, quota ledgers, and backup/provider copies are excluded.");
            return result;
        }
        result.put("scope","Selected active-database account/profile/record fields for this account incarnation, including unbound legacy fields only for preexisting-account compatibility. Private PDF is separately downloadable. Legacy nested/raw provider payloads, other-owner records, credentials, tokens, security metadata, shared caches, and backup/provider copies are omitted. Not a complete operator backup or historical vendor data statement.");
        return result;
    }
    private static ResponseStatusException fullUnavailable(){return new ResponseStatusException(HttpStatus.CONFLICT,"Full invite export ownership or consent could not be confirmed.");}
    static boolean validFullConsent(Document row){
        Object adult=row.get("betaAdultAcceptedAt");
        return Boolean.TRUE.equals(row.get("isEmailVerified"))&&!Boolean.TRUE.equals(row.get("deletionPending"))&&"full-v1".equals(row.get("betaPrivacyVersion"))&&(adult instanceof Date||adult instanceof java.time.Instant)&&adult.equals(row.get("betaConsentAt"));
    }
    private static boolean accountRow(OwnerScope.Identity owner,Document row){
        Object id=row.get("_id"),version=row.get("authVersion"),schema=row.get("ownershipSchema");
        return id!=null&&owner.accountId().equals(id.toString())&&Boolean.TRUE.equals(row.get("isActive"))
            &&(version==null?owner.authVersion()==0:version instanceof Number n&&n.longValue()==owner.authVersion())
            &&(owner.legacyUnboundAllowed()?schema==null:schema instanceof Number n&&n.intValue()==OwnerScope.CURRENT_SCHEMA);
    }
    private static boolean childRow(OwnerScope.Identity owner,Document row){
        Object id=row.get("ownerAccountId");
        return (id==null||id instanceof String)&&owner.canAccess((String)id);
    }
    private static ResponseStatusException tooLarge(){return new ResponseStatusException(HttpStatus.PAYLOAD_TOO_LARGE,"Export exceeds local limit.");}
    public boolean erase(String email,String password,String confirmation){
        if(!enabled||!SyntheticErasurePolicy.fixtureEmail(email))throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,"Account erasure is available only in a disposable synthetic validation environment.");
        if(!"DELETE MY ACCOUNT".equals(confirmation)||password==null||password.getBytes(StandardCharsets.UTF_8).length>72)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Confirm deletion and current password.");
        LocalPrivacySerialGate.LOCK.lock();
        try{
            var owner=OwnerScope.require(email);
            User user=users.findById(owner.accountId()).filter(owner::matches).orElseThrow(()->new ResponseStatusException(HttpStatus.UNAUTHORIZED));
            if(!Boolean.TRUE.equals(user.getIsActive())||user.getId()==null||user.getPassword()==null||!passwords.matches(password,user.getPassword()))
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Confirm deletion and current password.");
            long version=AccountCredentialStore.version(user);
            Criteria oldVersion=version==0?new Criteria().orOperator(Criteria.where("authVersion").is(0L),Criteria.where("authVersion").is(null)):Criteria.where("authVersion").is(version);
            Query mark=Query.query(new Criteria().andOperator(Criteria.where("_id").is(user.getId()),Criteria.where("email").is(email),Criteria.where("isActive").is(true),oldVersion));
            if(mongo.updateFirst(mark,new Update().set("isActive",false).set("authVersion",version+1).set("deletionPending",true),User.class).getModifiedCount()!=1)
                throw new ResponseStatusException(HttpStatus.CONFLICT,"Account changed. Sign in again.");
            return complete(email,user.getId());
        }finally{LocalPrivacySerialGate.LOCK.unlock();}
    }
    /** Return false on a retryable failure. Do not log the email, query, personal payload or exception. */
    boolean complete(String email,String id){
        if(!enabled||!SyntheticErasurePolicy.fixtureEmail(email)||id==null||id.isBlank())return false;
        LocalPrivacySerialGate.LOCK.lock();
        try{
            Query pending=Query.query(Criteria.where("_id").is(id).and("email").is(email).and("isActive").is(false).and("deletionPending").is(true));
            if(!mongo.exists(pending,User.class))return false;
            for(String collection:OWNED)mongo.remove(own(email),collection);
            for(String collection:OWNED)if(mongo.count(own(email),collection)!=0)return false;
            return mongo.remove(pending,User.class).getDeletedCount()==1;
        }catch(RuntimeException ex){return false;}finally{LocalPrivacySerialGate.LOCK.unlock();}
    }
    @Scheduled(fixedDelay=60000,initialDelay=60000)
    public void retryPending(){
        if(!enabled)return;
        LocalPrivacySerialGate.LOCK.lock();
        try{
            int failed=0;
            for(User user:mongo.find(Query.query(Criteria.where("deletionPending").is(true).and("isActive").is(false)).limit(20),User.class)){
                if(user.getId()==null||user.getEmail()==null||!complete(user.getEmail(),user.getId()))failed++;
            }
            // Aggregate-only operator signal; never log account identifiers, query or exception.
            if(failed>0)LOG.warn("Local account erasure retry batch has {} unresolved records",failed);
        }catch(RuntimeException ignored){LOG.warn("Local account erasure retry batch could not be checked");}finally{LocalPrivacySerialGate.LOCK.unlock();}
    }
}
