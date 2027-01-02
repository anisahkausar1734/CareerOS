package com.careeros.careeros_backend.service;

import com.careeros.careeros_backend.model.Project;
import com.careeros.careeros_backend.security.OwnerScope;
import com.careeros.careeros_backend.security.ScopedPortfolioApplicationQueries;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.data.mongodb.core.query.Criteria;
import com.careeros.careeros_backend.repository.ProjectRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import java.util.*;
import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
public class LocalPortfolioService {
    private final ProjectRepository projects;
    private final MongoTemplate mongo;
    @org.springframework.beans.factory.annotation.Autowired private CentralAiPolicy workspacePolicy;
    private static final Set<String> STATUSES=Set.of("PLANNED","IN_PROGRESS","COMPLETED","ARCHIVED");
    private static final Set<String> IMPROVEMENTS=Set.of("contribution","readme","tests","architecture","deployment","outcome","quality","security");
    public record Request(String projectName,String description,List<String> techStack,String status,String githubUrl,String liveUrl,String individualContribution,String achievements){
        public Request(String projectName,String description,List<String> techStack,String status,String githubUrl,String liveUrl){
            this(projectName,description,techStack,status,githubUrl,liveUrl,null,null);
        }
    }
    public record SavedEvidence(String repositoryUrl,String fetchedAt,String primaryLanguage,String treeStatus,List<String> stackSignals,List<String> observed,List<String> missing,List<String> unassessed,String manifestStatus,List<String> manifestFiles,List<String> dependencySignals,List<String> fileIndicators,String sourceStatus,Integer sourceCandidates,Integer sourceImplementationCount,Integer sourceTestCount,List<String> sourceSampleKinds,List<String> sourceIndicators,PublicRepositoryEvidenceService.ArchiveCoverage archiveCoverage,Project.PublicReviewSummary previousReview){}
    public record Entry(String id,String projectName,String description,List<String> techStack,String status,String githubUrl,String liveUrl,LocalDateTime createdAt,LocalDateTime updatedAt,String individualContribution,String achievements,List<String> completedImprovements,SavedEvidence publicEvidence){}
    public List<Entry> list(String email){
        OwnerScope.Identity scope=OwnerScope.require(email);
        return ownedList(scope).stream().map(LocalPortfolioService::entry).sorted(Comparator.comparing(Entry::updatedAt,Comparator.nullsLast(Comparator.reverseOrder()))).toList();
    }
    private List<Project> ownedList(OwnerScope.Identity scope){
        boolean full=FullInviteCreationBudget.active(workspacePolicy,scope);
        List<Project> rows=full?FullInviteCreationBudget.boundedList(mongo,scope,Project.class,FullInviteCreationBudget.PROJECTS):
            projects.findAllOwned(scope.email(),ScopedPortfolioApplicationQueries.owners(scope));
        if(full&&rows.stream().anyMatch(p->p==null||!scope.email().equals(p.getEmail())||!scope.accountId().equals(p.getOwnerAccountId())))throw FullInviteCreationBudget.unavailable();
        return rows.stream().filter(p->scope.email().equals(p.getEmail())&&scope.canAccess(p.getOwnerAccountId())).toList();
    }
    public Entry get(String email,String id){return entry(own(OwnerScope.require(email),id));}
    public Entry create(String email,Request request){
        OwnerScope.Identity scope=OwnerScope.require(email);
        Project p=Project.builder().email(scope.email()).ownerAccountId(scope.accountId()).createdAt(LocalDateTime.now()).build();
        apply(p,request);p.setCompletedImprovements(List.of());
        if(FullInviteCreationBudget.active(workspacePolicy,scope))FullInviteCreationBudget.reserve(mongo,scope,FullInviteCreationBudget.PROJECTS,ownedList(scope).size());
        return entry(projects.insert(p));
    }
    public Entry update(String email,String id,Request request){
        OwnerScope.Identity scope=OwnerScope.require(email);
        Project p=own(scope,id);Project candidate=new Project();apply(candidate,request);
        // Conditional field update, never a save/upsert or legacy ownership adoption.
        Update changes=new Update().set("projectName",candidate.getProjectName()).set("description",candidate.getDescription())
                .set("githubUrl",candidate.getGithubUrl()).set("liveUrl",candidate.getLiveUrl()).set("portfolioStatus",candidate.getPortfolioStatus())
                .set("techStack",candidate.getTechStack()).set("updatedAt",candidate.getUpdatedAt());
        if(request.individualContribution()!=null)changes.set("individualContribution",candidate.getIndividualContribution());
        if(request.achievements()!=null)changes.set("achievements",candidate.getAchievements());
        // URL change invalidates the previous public snapshot. Guard against a concurrent edit.
        boolean sameRepo=Objects.equals(p.getGithubUrl(),candidate.getGithubUrl());
        if(!sameRepo)for(String field:List.of("reviewedRepositoryUrl","publicReviewedAt","publicPrimaryLanguage","publicTreeStatus","publicStackSignals","publicObserved","publicMissing","publicUnassessed","publicManifestStatus","publicManifestFiles","publicDependencySignals","publicFileIndicators","publicSourceStatus","publicSourceCandidates","publicSourceImplementationCount","publicSourceTestCount","publicSourceSampleKinds","publicSourceIndicators","publicArchiveCoverage","previousPublicReview"))changes.unset(field);
        var query=ScopedPortfolioApplicationQueries.selected(scope,id,p.getOwnerAccountId()).addCriteria(Criteria.where("githubUrl").is(p.getGithubUrl()));
        Project updated=mongo.findAndModify(query,changes,
                FindAndModifyOptions.options().returnNew(true).upsert(false),Project.class);
        if(updated==null||!id.equals(updated.getId())||!scope.email().equals(updated.getEmail())||!Objects.equals(p.getOwnerAccountId(),updated.getOwnerAccountId()))throw missing();
        return entry(updated);
    }
    public record ProgressRequest(String improvementId,Boolean completed){}
    public Entry updateProgress(String email,String id,ProgressRequest request){
        if(request==null||request.improvementId()==null||!IMPROVEMENTS.contains(request.improvementId())||request.completed()==null)
            throw PrivateRecordValidation.bad("Invalid improvement checklist item");
        OwnerScope.Identity scope=OwnerScope.require(email);
        Project p=own(scope,id);
        var checks=new LinkedHashSet<>(items(p.getCompletedImprovements()));
        if(request.completed())checks.add(request.improvementId());else checks.remove(request.improvementId());
        // Update only the progress field, compare the observed list to avoid lost concurrent checks.
        var query=ScopedPortfolioApplicationQueries.selected(scope,id,p.getOwnerAccountId()).addCriteria(Criteria.where("completedImprovements").is(p.getCompletedImprovements()));
        Project updated=mongo.findAndModify(query,new Update().set("completedImprovements",List.copyOf(checks)).set("updatedAt",LocalDateTime.now()),
            FindAndModifyOptions.options().returnNew(true).upsert(false),Project.class);
        if(updated==null||!id.equals(updated.getId())||!scope.email().equals(updated.getEmail())||!Objects.equals(p.getOwnerAccountId(),updated.getOwnerAccountId()))
            throw new ResponseStatusException(HttpStatus.CONFLICT,"Project changed; refresh your portfolio and retry.");
        return entry(updated);
    }
    public void delete(String email,String id){
        OwnerScope.Identity scope=OwnerScope.require(email);Project p=own(scope,id);
        if(mongo.remove(ScopedPortfolioApplicationQueries.selected(scope,id,p.getOwnerAccountId()),Project.class).getDeletedCount()!=1)throw missing();
    }
    // Check ownership and matching public URL BEFORE making a provider call.
    public void authorizePublicReview(String email,String id,String url){
        if(id.isBlank()||id.length()>150)throw PrivateRecordValidation.bad("Invalid project identifier");
        Project p=own(OwnerScope.require(email),id);
        requireMatchingRepository(p,url);
    }
    private static void requireMatchingRepository(Project p,String url){
        if(!PublicRepositoryEvidenceService.normalize(p.getGithubUrl()).equals(PublicRepositoryEvidenceService.normalize(url)))
            throw new ResponseStatusException(HttpStatus.CONFLICT,"Project repository changed; save the matching URL first.");
    }
    public Entry savePublicReview(String email,String id,PublicRepositoryEvidenceService.Report report){
        OwnerScope.Identity scope=OwnerScope.require(email);
        Project p=own(scope,id);requireMatchingRepository(p,report.repositoryUrl());
        Update changes=new Update().set("reviewedRepositoryUrl",report.repositoryUrl()).set("publicReviewedAt",report.fetchedAt().toString())
                .set("publicPrimaryLanguage",report.primaryLanguage()).set("publicTreeStatus",report.treeStatus()).set("publicStackSignals",report.stackSignals())
                .set("publicObserved",categories(report,"OBSERVED")).set("publicMissing",categories(report,"NOT_FOUND")).set("publicUnassessed",categories(report,"NOT_ASSESSED"))
                .set("publicManifestStatus",report.manifestStatus()).set("publicManifestFiles",report.manifestFiles())
                .set("publicDependencySignals",report.dependencySignals()).set("publicFileIndicators",report.fileIndicators())
                .set("publicSourceStatus",report.sourceStatus()).set("publicSourceCandidates",report.sourceCandidates())
                .set("publicSourceImplementationCount",report.sourceImplementationCount()).set("publicSourceTestCount",report.sourceTestCount())
                .set("publicSourceSampleKinds",report.sourceSampleKinds()).set("publicSourceIndicators",report.sourceIndicators()).set("publicArchiveCoverage",report.archiveCoverage());
        var old=p.getPublicArchiveCoverage();
        if(old!=null&&report.archiveCoverage()!=null&&!Objects.equals(old.commitSha(),report.archiveCoverage().commitSha())&&"CHECKED_ARCHIVE".equals(p.getPublicSourceStatus())&&"CHECKED_ARCHIVE".equals(report.sourceStatus()))
            changes.set("previousPublicReview",new Project.PublicReviewSummary(p.getPublicReviewedAt(),old.commitSha(),items(p.getPublicSourceIndicators()),old.meaningfulImplementation(),old.meaningfulTests()));
        var query=ScopedPortfolioApplicationQueries.selected(scope,id,p.getOwnerAccountId()).addCriteria(Criteria.where("githubUrl").is(p.getGithubUrl()));
        query.addCriteria(Criteria.where("publicReviewedAt").is(p.getPublicReviewedAt()));
        Project updated=mongo.findAndModify(query,changes,FindAndModifyOptions.options().returnNew(true).upsert(false),Project.class);
        if(updated==null||!id.equals(updated.getId())||!scope.email().equals(updated.getEmail())||!Objects.equals(p.getOwnerAccountId(),updated.getOwnerAccountId()))throw missing();
        return entry(updated);
    }
    private static List<String> categories(PublicRepositoryEvidenceService.Report report,String status){
        return report.assessments().stream().filter(x->status.equals(x.status())).map(PublicRepositoryEvidenceService.Signal::category).toList();
    }
    private Project own(OwnerScope.Identity scope,String id){
        FullInviteCreationBudget.active(workspacePolicy,scope);
        PrivateRecordValidation.identifier(id);
        return projects.findOwnedById(scope.email(),id,ScopedPortfolioApplicationQueries.owners(scope))
                .filter(p->id.equals(p.getId())&&scope.email().equals(p.getEmail())&&scope.canAccess(p.getOwnerAccountId())).orElseThrow(LocalPortfolioService::missing);
    }
    private static ResponseStatusException missing(){return new ResponseStatusException(HttpStatus.NOT_FOUND,"Project not found");}
    private static void apply(Project p,Request r){
        String name=PrivateRecordValidation.label(r.projectName(),150,"Project name",true);
        String description=PrivateRecordValidation.optional(r.description(),3000,"Description");
        String repo=PrivateRecordValidation.repository(r.githubUrl());
        String live=PrivateRecordValidation.https(r.liveUrl(),"Demo URL");
        String status=PrivateRecordValidation.status(r.status(),STATUSES);
        List<String> tags=PrivateRecordValidation.uniqueTags(r.techStack(),30,"Technology");
        p.setIndividualContribution(PrivateRecordValidation.optional(r.individualContribution(),1600,"Individual contribution"));
        p.setAchievements(PrivateRecordValidation.optional(r.achievements(),1200,"Achievements"));
        p.setProjectName(name);p.setDescription(description);p.setGithubUrl(repo);p.setLiveUrl(live);p.setPortfolioStatus(status);p.setTechStack(List.copyOf(tags));p.setUpdatedAt(LocalDateTime.now());
        // Preserve historical engineering analysis, but this view does not expose it or claim it is current.
    }
    private static List<String> items(List<String> list){return list==null?List.of():list;}
    private static SavedEvidence evidence(Project p){
        if(p.getReviewedRepositoryUrl()==null||p.getPublicReviewedAt()==null)return null;
        try{requireMatchingRepository(p,p.getReviewedRepositoryUrl());}catch(ResponseStatusException ex){return null;}
        return new SavedEvidence(p.getReviewedRepositoryUrl(),p.getPublicReviewedAt(),p.getPublicPrimaryLanguage(),p.getPublicTreeStatus(),items(p.getPublicStackSignals()),items(p.getPublicObserved()),items(p.getPublicMissing()),items(p.getPublicUnassessed()),p.getPublicManifestStatus()==null?"FILENAME_ONLY":p.getPublicManifestStatus(),items(p.getPublicManifestFiles()),items(p.getPublicDependencySignals()),items(p.getPublicFileIndicators()),p.getPublicSourceStatus()==null?"NOT_REQUESTED":p.getPublicSourceStatus(),p.getPublicSourceCandidates(),p.getPublicSourceImplementationCount(),p.getPublicSourceTestCount(),items(p.getPublicSourceSampleKinds()),items(p.getPublicSourceIndicators()),p.getPublicArchiveCoverage(),p.getPreviousPublicReview());
    }
    private static Entry entry(Project p){
        return new Entry(p.getId(),p.getProjectName(),p.getDescription(),p.getTechStack()==null?List.of():p.getTechStack(),p.getPortfolioStatus()==null?"UNSPECIFIED":p.getPortfolioStatus(),p.getGithubUrl(),p.getLiveUrl(),p.getCreatedAt(),p.getUpdatedAt(),p.getIndividualContribution(),p.getAchievements(),items(p.getCompletedImprovements()),evidence(p));
    }
}
