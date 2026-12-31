package com.careeros.careeros_backend.service;

import com.careeros.careeros_backend.dto.ApplicationRequest;
import com.careeros.careeros_backend.model.Application;
import com.careeros.careeros_backend.model.Project;
import com.careeros.careeros_backend.model.User;
import com.careeros.careeros_backend.repository.ApplicationRepository;
import com.careeros.careeros_backend.repository.ProjectRepository;
import com.careeros.careeros_backend.security.OwnerScope;
import com.mongodb.client.result.DeleteResult;
import org.bson.Document;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import org.springframework.web.server.ResponseStatusException;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

class ScopedPortfolioTrackerTest {
    private static final String EMAIL="fixture@example.test";
    private final ProjectRepository projects=mock(ProjectRepository.class);
    private final ApplicationRepository applications=mock(ApplicationRepository.class);
    private final MongoTemplate mongo=mock(MongoTemplate.class);
    private final LocalPortfolioService portfolio=new LocalPortfolioService(projects,mongo);
    private final ApplicationService tracker=new ApplicationService(applications,mongo);
    private static void scope(String owner,boolean legacy){
        var request=new MockHttpServletRequest();
        OwnerScope.bind(request,User.builder().id(owner).email(EMAIL).isActive(true).authVersion(0L)
                .ownershipSchema(legacy?null:OwnerScope.CURRENT_SCHEMA).build());
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));
        SecurityContextHolder.getContext().setAuthentication(UsernamePasswordAuthenticationToken.authenticated(EMAIL,null,List.of()));
    }
    @AfterEach void clear(){RequestContextHolder.resetRequestAttributes();SecurityContextHolder.clearContext();}
    private static Project project(String id,String owner){return Project.builder().id(id).email(EMAIL).ownerAccountId(owner).projectName("Synthetic project").build();}
    private static Application application(String id,String owner){return Application.builder().id(id).email(EMAIL).ownerAccountId(owner).company("Fictional").role("Example").status("SAVED").listingId("listing-fixture").build();}
    private static LocalPortfolioService.Request projectRequest(){return new LocalPortfolioService.Request("Updated synthetic project","Description",List.of("Java"),"PLANNED",null,null);}
    private static ApplicationRequest applicationRequest(){var r=new ApplicationRequest();r.setEmail(EMAIL);r.setCompany("Fictional");r.setRole("Example");r.setStatus("APPLIED");r.setListingId("listing-fixture");return r;}
    private static boolean exact(Query q,String id,String owner){
        Document d=q.getQueryObject();return id.equals(d.get("_id"))&&EMAIL.equals(d.get("email"))
                &&d.containsKey("ownerAccountId")&&java.util.Objects.equals(owner,d.get("ownerAccountId"));
    }

    @Test void newAccountCannotReadSameEmailLegacyOrPriorIncarnationEvenIfRepositoryReturnsThem(){
        scope("new-id",false);
        var oldProject=project("old-project","old-id");var legacyProject=project("legacy-project",null);var currentProject=project("new-project","new-id");
        when(projects.findAllOwned(EMAIL,List.of("new-id"))).thenReturn(List.of(oldProject,legacyProject,currentProject));
        when(projects.findOwnedById(EMAIL,"old-project",List.of("new-id"))).thenReturn(Optional.of(oldProject));
        when(projects.findOwnedById(EMAIL,"legacy-project",List.of("new-id"))).thenReturn(Optional.of(legacyProject));
        assertEquals(List.of("new-project"),portfolio.list(EMAIL).stream().map(LocalPortfolioService.Entry::id).toList());
        assertThrows(ResponseStatusException.class,()->portfolio.get(EMAIL,"old-project"));
        assertThrows(ResponseStatusException.class,()->portfolio.delete(EMAIL,"legacy-project"));
        var oldApp=application("old-app","old-id");var legacyApp=application("legacy-app",null);var currentApp=application("new-app","new-id");
        when(applications.findAllOwned(EMAIL,List.of("new-id"))).thenReturn(List.of(oldApp,legacyApp,currentApp));
        when(applications.findOwnedById(EMAIL,"old-app",List.of("new-id"))).thenReturn(Optional.of(oldApp));
        when(applications.findOwnedById(EMAIL,"legacy-app",List.of("new-id"))).thenReturn(Optional.of(legacyApp));
        assertEquals(List.of("new-app"),tracker.getApplications(EMAIL).stream().map(Application::getId).toList());
        assertThrows(ResponseStatusException.class,()->tracker.editApplication(EMAIL,"old-app",applicationRequest()));
        assertThrows(ResponseStatusException.class,()->tracker.deleteApplication("legacy-app"));
        verifyNoInteractions(mongo);
    }

    @Test void hostedRejectsAdvancedFieldWritesAndRedactsUnexpectedNestedRows(){
        scope("new-id",false);org.springframework.test.util.ReflectionTestUtils.setField(tracker,"hostedPilot",true);
        var r=applicationRequest();r.setContacts(List.of());
        assertEquals(403,assertThrows(ResponseStatusException.class,()->tracker.addApplication(r)).getStatusCode().value());
        var existing=application("a","new-id");existing.setContacts(List.of(new Application.Contact("c","Synthetic",null,null,null,null,null)));
        existing.setRequirements("Private text");existing.setTags(List.of("Research"));existing.setPinned(true);existing.setReminderLeadDays(5);
        when(applications.findOwnedById(EMAIL,"a",List.of("new-id"))).thenReturn(Optional.of(existing));
        assertEquals(403,assertThrows(ResponseStatusException.class,()->tracker.editApplication(EMAIL,"a",r)).getStatusCode().value());
        when(applications.findAllOwned(EMAIL,List.of("new-id"))).thenReturn(List.of(existing));
        var visible=tracker.getApplications(EMAIL).get(0);
        assertNull(visible.getContacts());assertNull(visible.getRequirements());assertNotNull(existing.getContacts());assertEquals("Private text",existing.getRequirements());
        assertEquals(List.of("Research"),visible.getTags());assertTrue(visible.getPinned());assertEquals(5,visible.getReminderLeadDays());
        var normal=applicationRequest();normal.setTags(List.of("Research"));normal.setPinned(false);normal.setReminderLeadDays(0);
        when(applications.findAllOwned(EMAIL,List.of("new-id"))).thenReturn(List.of());when(applications.insert(any(Application.class))).thenAnswer(i->i.getArgument(0));
        assertEquals(List.of("Research"),tracker.addApplication(normal).getTags());
        verifyNoInteractions(mongo);
    }

    @Test void legacyAccountEditsButNeverAdoptsUnboundRecords(){
        scope("existing-id",true);var owners=Arrays.asList("existing-id",null);
        var legacyProject=project("legacy-project",null);
        when(projects.findOwnedById(EMAIL,"legacy-project",owners)).thenReturn(Optional.of(legacyProject));
        assertEquals("legacy-project",portfolio.get(EMAIL,"legacy-project").id());
        var changed=project("legacy-project",null);changed.setProjectName("Updated synthetic project");
        when(mongo.findAndModify(any(Query.class),any(Update.class),any(FindAndModifyOptions.class),eq(Project.class))).thenAnswer(i->{
            assertTrue(exact(i.getArgument(0),"legacy-project",null));
            Update u=i.getArgument(1);Document set=(Document)u.getUpdateObject().get("$set");
            assertFalse(set.containsKey("ownerAccountId"));assertFalse(set.containsKey("email"));
            assertEquals("Updated synthetic project",set.getString("projectName"));
            FindAndModifyOptions opts=i.getArgument(2);assertFalse(opts.isUpsert());assertTrue(opts.isReturnNew());
            return changed;
        });
        assertEquals("Updated synthetic project",portfolio.update(EMAIL,"legacy-project",projectRequest()).projectName());
        assertNull(legacyProject.getOwnerAccountId());assertEquals("Synthetic project",legacyProject.getProjectName());
        var legacyApp=application("legacy-app",null);
        when(applications.findOwnedById(EMAIL,"legacy-app",owners)).thenReturn(Optional.of(legacyApp));
        var changedApp=application("legacy-app",null);changedApp.setStatus("APPLIED");changedApp.setRevision(1L);
        when(mongo.findAndModify(any(Query.class),any(Update.class),any(FindAndModifyOptions.class),eq(Application.class))).thenAnswer(i->{
            assertTrue(exact(i.getArgument(0),"legacy-app",null));
            Update u=i.getArgument(1);Document set=(Document)u.getUpdateObject().get("$set");
            assertFalse(set.containsKey("ownerAccountId"));assertFalse(set.containsKey("listingId"));
            assertTrue(i.<Query>getArgument(0).getQueryObject().containsKey("revision"));assertNull(i.<Query>getArgument(0).getQueryObject().get("revision"));
            assertEquals(1L,set.get("revision"));return changedApp;
        });
        assertEquals("APPLIED",tracker.editApplication(EMAIL,"legacy-app",applicationRequest()).getStatus());
        assertNull(legacyApp.getOwnerAccountId());assertEquals("SAVED",legacyApp.getStatus());
        when(projects.findOwnedById(EMAIL,"other",owners)).thenReturn(Optional.of(project("other","different-id")));
        assertThrows(ResponseStatusException.class,()->portfolio.get(EMAIL,"other"));
        verify(projects,never()).save(any(Project.class));verify(applications,never()).save(any(Application.class));
    }

    @Test void newRecordsStampOwnerAndListingIdIsIncarnationSpecific(){
        scope("new-id",false);
        when(projects.insert(any(Project.class))).thenAnswer(i->{Project p=i.getArgument(0);assertEquals("new-id",p.getOwnerAccountId());p.setId("inserted-project");return p;});
        assertEquals("inserted-project",portfolio.create(EMAIL,projectRequest()).id());
        when(applications.findAllOwned(eq(EMAIL),anyList())).thenReturn(List.of(application("old-listing","old-id"),application("legacy-listing",null)));
        when(applications.insert(any(Application.class))).thenAnswer(i->i.getArgument(0));
        var first=tracker.addApplication(applicationRequest());assertEquals("new-id",first.getOwnerAccountId());
        scope("another-id",false);
        var second=tracker.addApplication(applicationRequest());assertEquals("another-id",second.getOwnerAccountId());
        assertNotEquals(first.getId(),second.getId());assertTrue(second.getId().startsWith("listing-"));
        verify(applications,never()).save(any(Application.class));
    }

    @Test void improvementUpdateIsNarrowScopedAndNeverUpserts(){
        scope("new-id",false);
        var p=project("p","new-id");p.setCompletedImprovements(List.of("readme"));
        when(projects.findOwnedById(EMAIL,"p",List.of("new-id"))).thenReturn(Optional.of(p));
        var updated=project("p","new-id");updated.setCompletedImprovements(List.of("readme","tests"));
        when(mongo.findAndModify(any(Query.class),any(Update.class),any(FindAndModifyOptions.class),eq(Project.class))).thenAnswer(i->{
            Query query=i.getArgument(0);assertTrue(exact(query,"p","new-id"));
            assertEquals(List.of("readme"),query.getQueryObject().get("completedImprovements"));
            Document set=(Document)((Update)i.getArgument(1)).getUpdateObject().get("$set");
            assertEquals(List.of("readme","tests"),set.get("completedImprovements"));
            assertEquals(java.util.Set.of("completedImprovements","updatedAt"),set.keySet());
            assertFalse(((FindAndModifyOptions)i.getArgument(2)).isUpsert());return updated;
        });
        assertEquals(List.of("readme","tests"),portfolio.updateProgress(EMAIL,"p",new LocalPortfolioService.ProgressRequest("tests",true)).completedImprovements());
        assertThrows(ResponseStatusException.class,()->portfolio.updateProgress(EMAIL,"p",new LocalPortfolioService.ProgressRequest(null,true)));
        assertThrows(ResponseStatusException.class,()->portfolio.updateProgress(EMAIL,"p",new LocalPortfolioService.ProgressRequest("not-valid",true)));
        verify(projects,never()).save(any(Project.class));
    }

    @Test void disappearedOrReassignedRowsDoNotUpsertOrDeleteNewOwner(){
        scope("new-id",false);var owners=List.of("new-id");
        when(projects.findOwnedById(EMAIL,"p",owners)).thenReturn(Optional.of(project("p","new-id")));
        when(mongo.findAndModify(any(Query.class),any(Update.class),any(FindAndModifyOptions.class),eq(Project.class))).thenAnswer(i->{
            assertTrue(exact(i.getArgument(0),"p","new-id"));return null;
        });
        when(mongo.remove(any(Query.class),eq(Project.class))).thenAnswer(i->{assertTrue(exact(i.getArgument(0),"p","new-id"));return DeleteResult.acknowledged(0);});
        assertThrows(ResponseStatusException.class,()->portfolio.update(EMAIL,"p",projectRequest()));
        assertThrows(ResponseStatusException.class,()->portfolio.delete(EMAIL,"p"));
        when(applications.findOwnedById(EMAIL,"a",owners)).thenReturn(Optional.of(application("a","new-id")));
        when(mongo.findAndModify(any(Query.class),any(Update.class),any(FindAndModifyOptions.class),eq(Application.class))).thenAnswer(i->{
            assertTrue(exact(i.getArgument(0),"a","new-id"));return null;
        });
        when(mongo.remove(any(Query.class),eq(Application.class))).thenAnswer(i->{assertTrue(exact(i.getArgument(0),"a","new-id"));return DeleteResult.acknowledged(0);});
        assertThrows(ResponseStatusException.class,()->tracker.updateStatus("a","APPLIED"));
        assertThrows(ResponseStatusException.class,()->tracker.deleteApplication("a"));
        verify(projects,never()).save(any(Project.class));verify(applications,never()).save(any(Application.class));
        verify(projects,never()).insert(any(Project.class));verify(applications,never()).insert(any(Application.class));
    }

    @Test void fullInviteTrackerAdvancedFieldsRemainExactOwnerScoped(){
        scope("new-id",false);
        org.springframework.test.util.ReflectionTestUtils.setField(tracker,"hostedPilot",true);
        CentralAiPolicy policy=mock(CentralAiPolicy.class);
        org.springframework.test.util.ReflectionTestUtils.setField(tracker,"workspacePolicy",policy);
        when(policy.fullInviteConfigured()).thenReturn(true);when(policy.fullInviteFor(EMAIL)).thenReturn(true);
        var r=applicationRequest();r.setContacts(List.of());r.setRequirements("Private documented requirements");
        when(applications.findAllOwned(EMAIL,List.of("new-id"))).thenReturn(List.of());when(applications.insert(any(Application.class))).thenAnswer(i->i.getArgument(0));
        when(mongo.find(any(Query.class),eq(Application.class))).thenAnswer(i->{assertEquals(101,i.<Query>getArgument(0).getLimit());return List.of();});
        when(mongo.findOne(any(Query.class),eq(Document.class),eq(FullInviteCreationBudget.COLLECTION))).thenReturn(
            new Document("_id","beta-create:applications:new-id").append("email",EMAIL).append("ownerAccountId","new-id").append("resource","applications").append("count",0L));
        when(mongo.updateFirst(any(Query.class),any(Update.class),eq(Document.class),eq(FullInviteCreationBudget.COLLECTION))).thenReturn(com.mongodb.client.result.UpdateResult.acknowledged(1,1L,null));
        var created=tracker.addApplication(r);assertEquals("Private documented requirements",tracker.visible(created).getRequirements());
        var foreign=application("foreign","old-id");foreign.setRequirements("Private text");
        assertNull(tracker.visible(foreign).getRequirements());
        var legacy=application("legacy",null);legacy.setRequirements("Legacy private text");
        assertNull(tracker.visible(legacy).getRequirements());
        when(policy.fullInviteFor(EMAIL)).thenReturn(false);
        assertNull(tracker.visible(created).getRequirements());
        assertEquals(403,assertThrows(ResponseStatusException.class,()->tracker.addApplication(r)).getStatusCode().value());
        assertEquals(503,assertThrows(ResponseStatusException.class,()->tracker.addApplication(applicationRequest())).getStatusCode().value());
    }
}
