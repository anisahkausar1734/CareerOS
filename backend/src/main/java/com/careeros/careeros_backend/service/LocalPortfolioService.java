package com.careeros.careeros_backend.service;

import com.careeros.careeros_backend.model.Project;
import com.careeros.careeros_backend.security.OwnerScope;
import com.careeros.careeros_backend.security.ScopedPortfolioApplicationQueries;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.query.Update;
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
    private static final Set<String> STATUSES=Set.of("PLANNED","IN_PROGRESS","COMPLETED","ARCHIVED");
    public record Request(String projectName,String description,List<String> techStack,String status,String githubUrl,String liveUrl){}
    public record Entry(String id,String projectName,String description,List<String> techStack,String status,String githubUrl,String liveUrl,LocalDateTime createdAt,LocalDateTime updatedAt){}
    public List<Entry> list(String email){
        OwnerScope.Identity scope=OwnerScope.require(email);
        return projects.findAllOwned(scope.email(),ScopedPortfolioApplicationQueries.owners(scope)).stream()
                .filter(p->scope.email().equals(p.getEmail())&&scope.canAccess(p.getOwnerAccountId()))
                .map(LocalPortfolioService::entry).sorted(Comparator.comparing(Entry::updatedAt,Comparator.nullsLast(Comparator.reverseOrder()))).toList();
    }
    public Entry get(String email,String id){return entry(own(OwnerScope.require(email),id));}
    public Entry create(String email,Request request){
        OwnerScope.Identity scope=OwnerScope.require(email);
        Project p=Project.builder().email(scope.email()).ownerAccountId(scope.accountId()).createdAt(LocalDateTime.now()).build();
        apply(p,request);return entry(projects.insert(p));
    }
    public Entry update(String email,String id,Request request){
        OwnerScope.Identity scope=OwnerScope.require(email);
        Project p=own(scope,id);Project candidate=new Project();apply(candidate,request);
        // Conditional field update, never a save/upsert or legacy ownership adoption.
        Update changes=new Update().set("projectName",candidate.getProjectName()).set("description",candidate.getDescription())
                .set("githubUrl",candidate.getGithubUrl()).set("liveUrl",candidate.getLiveUrl()).set("portfolioStatus",candidate.getPortfolioStatus())
                .set("techStack",candidate.getTechStack()).set("updatedAt",candidate.getUpdatedAt());
        Project updated=mongo.findAndModify(ScopedPortfolioApplicationQueries.selected(scope,id,p.getOwnerAccountId()),changes,
                FindAndModifyOptions.options().returnNew(true).upsert(false),Project.class);
        if(updated==null||!id.equals(updated.getId())||!scope.email().equals(updated.getEmail())||!Objects.equals(p.getOwnerAccountId(),updated.getOwnerAccountId()))throw missing();
        return entry(updated);
    }
    public void delete(String email,String id){
        OwnerScope.Identity scope=OwnerScope.require(email);Project p=own(scope,id);
        if(mongo.remove(ScopedPortfolioApplicationQueries.selected(scope,id,p.getOwnerAccountId()),Project.class).getDeletedCount()!=1)throw missing();
    }
    private Project own(OwnerScope.Identity scope,String id){
        return projects.findOwnedById(scope.email(),id,ScopedPortfolioApplicationQueries.owners(scope))
                .filter(p->id.equals(p.getId())&&scope.email().equals(p.getEmail())&&scope.canAccess(p.getOwnerAccountId())).orElseThrow(LocalPortfolioService::missing);
    }
    private static ResponseStatusException missing(){return new ResponseStatusException(HttpStatus.NOT_FOUND,"Project not found");}
    private static void apply(Project p,Request r){
        String name=PrivateRecordValidation.required(r.projectName(),150,"Project name");
        String description=PrivateRecordValidation.optional(r.description(),3000,"Description");
        String repo=PrivateRecordValidation.https(r.githubUrl(),"Repository URL");
        String live=PrivateRecordValidation.https(r.liveUrl(),"Demo URL");
        String status=PrivateRecordValidation.status(r.status(),STATUSES);
        if(r.techStack()!=null&&r.techStack().size()>30)throw PrivateRecordValidation.bad("Enter at most 30 technologies");
        Set<String> tags=new LinkedHashSet<>();
        if(r.techStack()!=null)for(String tag:r.techStack())tags.add(PrivateRecordValidation.required(tag,80,"Technology"));
        p.setProjectName(name);p.setDescription(description);p.setGithubUrl(repo);p.setLiveUrl(live);p.setPortfolioStatus(status);p.setTechStack(List.copyOf(tags));p.setUpdatedAt(LocalDateTime.now());
        // Preserve historical engineering analysis, but this view does not expose it or claim it is current.
    }
    private static Entry entry(Project p){
        return new Entry(p.getId(),p.getProjectName(),p.getDescription(),p.getTechStack()==null?List.of():p.getTechStack(),p.getPortfolioStatus()==null?"UNSPECIFIED":p.getPortfolioStatus(),p.getGithubUrl(),p.getLiveUrl(),p.getCreatedAt(),p.getUpdatedAt());
    }
}
