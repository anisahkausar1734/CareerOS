package com.careeros.careeros_backend.service;

import com.careeros.careeros_backend.model.Project;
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
    private static final Set<String> STATUSES=Set.of("PLANNED","IN_PROGRESS","COMPLETED","ARCHIVED");
    public record Request(String projectName,String description,List<String> techStack,String status,String githubUrl,String liveUrl){}
    public record Entry(String id,String projectName,String description,List<String> techStack,String status,String githubUrl,String liveUrl,LocalDateTime createdAt,LocalDateTime updatedAt){}
    public List<Entry> list(String email){
        return projects.findByEmail(email).stream().map(LocalPortfolioService::entry).sorted(Comparator.comparing(Entry::updatedAt,Comparator.nullsLast(Comparator.reverseOrder()))).toList();
    }
    public Entry get(String email,String id){return entry(own(email,id));}
    public Entry create(String email,Request request){Project p=Project.builder().email(email).createdAt(LocalDateTime.now()).build();apply(p,request);return entry(projects.save(p));}
    public Entry update(String email,String id,Request request){Project p=own(email,id);apply(p,request);return entry(projects.save(p));}
    public void delete(String email,String id){projects.delete(own(email,id));}
    private Project own(String email,String id){return projects.findById(id).filter(p->email.equals(p.getEmail())).orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND,"Project not found"));}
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
