package com.careeros.careeros_backend.service;
import com.careeros.careeros_backend.model.*;
import com.careeros.careeros_backend.repository.*;
import com.mongodb.client.result.DeleteResult;
import org.bson.Document;
import org.junit.jupiter.api.*;
import org.springframework.data.mongodb.core.*;
import org.springframework.data.mongodb.core.query.*;
import org.springframework.web.server.ResponseStatusException;
import java.time.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

class CentralAiServiceTest {
    final String EMAIL="fixture@example.test";
    final User owner=User.builder().id("owner").email(EMAIL).isActive(true).authVersion(0L).ownershipSchema(1).build();
    final MongoTemplate mongo=mock(MongoTemplate.class);
    final StudentProfileRepository profiles=mock(StudentProfileRepository.class);
    final UserRepository users=mock(UserRepository.class);
    final CentralAiQuota quota=mock(CentralAiQuota.class);
    final CentralAiIntegrity integrity=mock(CentralAiIntegrity.class);
    final CentralAiProvider provider=mock(CentralAiProvider.class);
    final CentralAiPolicy policy=mock(CentralAiPolicy.class);
    final AiFeatureContext featureContext=mock(AiFeatureContext.class);
    final AiThreadService threads=mock(AiThreadService.class);
    final CentralAiService service=new CentralAiService(policy,mongo,profiles,users,quota,integrity,provider,featureContext,threads);
    final Map<String,AiCopilotRecord> rows=new HashMap<>();
    final String reservation=UUID.randomUUID().toString();
    static Object field(AiCopilotRecord row,String name){try{var f=AiCopilotRecord.class.getDeclaredField(name.equals("_id")?"id":name);f.setAccessible(true);return f.get(row);}catch(Exception failed){throw new AssertionError(failed);}}
    static boolean match(AiCopilotRecord row,Query q){return q.getQueryObject().entrySet().stream().allMatch(e->Objects.equals(field(row,e.getKey()),e.getValue()));}
    @BeforeEach void bind(){
        OwnerTestContext.bind(owner);when(users.findById("owner")).thenReturn(Optional.of(owner));when(policy.localRelease()).thenReturn(true);
        when(policy.current()).thenReturn(Optional.of(CentralAiProtocolTest.config()));when(quota.reserve(anyString(),any())).thenReturn(reservation);
        when(mongo.findOne(any(Query.class),eq(AiCopilotRecord.class))).thenAnswer(i->rows.values().stream().filter(r->match(r,i.getArgument(0))).findFirst().orElse(null));
        when(mongo.find(any(Query.class),eq(AiCopilotRecord.class))).thenAnswer(i->rows.values().stream().filter(r->match(r,i.getArgument(0))).toList());
        when(mongo.insert(any(AiCopilotRecord.class))).thenAnswer(i->{AiCopilotRecord row=i.getArgument(0);if(rows.containsKey(row.getId()))throw new org.springframework.dao.DuplicateKeyException("fixture");rows.put(row.getId(),row);return row;});
        when(mongo.findAndModify(any(Query.class),any(Update.class),any(FindAndModifyOptions.class),eq(AiCopilotRecord.class))).thenAnswer(i->{
            Query q=i.getArgument(0);var row=rows.values().stream().filter(r->match(r,q)).findFirst().orElse(null);if(row==null)return null;
            Document set=(Document)i.<Update>getArgument(1).getUpdateObject().get("$set");
            set.forEach((k,v)->{try{var f=AiCopilotRecord.class.getDeclaredField(k);f.setAccessible(true);f.set(row,v);}catch(Exception failed){throw new AssertionError(failed);}});
            return row;
        });
        when(mongo.remove(any(Query.class),eq(AiCopilotRecord.class))).thenAnswer(i->{long before=rows.size();rows.values().removeIf(r->match(r,i.getArgument(0)));return DeleteResult.acknowledged(before-rows.size());});
    }
    @AfterEach void clear(){OwnerTestContext.clear();}
    private AiCopilotProtocol.PreviewRequest request(String question,boolean regenerate){return new AiCopilotProtocol.PreviewRequest(UUID.randomUUID().toString(),question,"ENGLISH",false,regenerate);}
    private AiCopilotProtocol.GenerateRequest generate(AiCopilotProtocol.PreviewRequest request,CentralAiService.Preview preview){return new AiCopilotProtocol.GenerateRequest(request.operationId(),request.question(),request.language(),request.includeProfile(),request.regenerate(),preview.previewToken(),true,true);}
    private static CentralAiProvider.Result answer(){return new CentralAiProvider.Result(new AiCopilotProtocol.Answer("Practice SQL.",List.of("Try joins."),List.of()),100,20);}
    @Test void hostedSmokeServiceIndependentlyRequiresExactOwnerAndFixture(){
        when(policy.hosted()).thenReturn(true);when(policy.hostedValidationFor(EMAIL)).thenReturn(true);
        when(provider.call(any(),any())).thenReturn(answer());
        var bad=request("Private task",false);
        assertThrows(ResponseStatusException.class,()->service.preview(EMAIL,bad));
        verifyNoInteractions(provider,quota,profiles,threads,featureContext);
        var q=request(com.careeros.careeros_backend.config.HostedValidationPolicy.QUESTION,false);
        var preview=service.preview(EMAIL,q);assertFalse(preview.includeProfile());assertFalse(preview.includeFeatureContext());
        verifyNoInteractions(provider,quota,profiles,threads,featureContext);
        assertEquals("SUCCEEDED",service.generate(EMAIL,generate(q,preview)).status());
        assertEquals("SUCCEEDED",service.list(EMAIL).get(0).status());
        verify(provider,times(1)).call(any(),any());
        assertThrows(ResponseStatusException.class,()->service.delete(EMAIL,UUID.randomUUID().toString(),1L));
        when(policy.hostedValidationFor(EMAIL)).thenReturn(false);
        assertThrows(ResponseStatusException.class,()->service.list(EMAIL));
    }
    @Test void fullInviteContextFreeConsentAndHistoryRemainPrivateAfterExpiry(){
        when(policy.hosted()).thenReturn(true);when(policy.fullInviteConfigured()).thenReturn(true);when(policy.fullInviteFor(EMAIL)).thenReturn(true);when(policy.fullInviteOwner(owner)).thenReturn(true);when(policy.fullGroqFor(EMAIL)).thenReturn(true);
        when(provider.call(any(),any())).thenReturn(answer());
        var personal=new AiCopilotProtocol.PreviewRequest(UUID.randomUUID().toString(),"General career guidance","ENGLISH",true,false);
        assertThrows(ResponseStatusException.class,()->service.preview(EMAIL,personal));assertThrows(ResponseStatusException.class,()->service.preview(EMAIL,request("General career guidance",true)));verifyNoInteractions(provider,quota,profiles,threads,featureContext);
        var q=request("How should a student learn SQL?",false);var preview=service.preview(EMAIL,q);assertFalse(preview.includeProfile());assertFalse(preview.includeFeatureContext());assertTrue(preview.userPayload().contains("\"context\":{}"));verifyNoInteractions(provider,quota,profiles,threads,featureContext);
        var result=service.generate(EMAIL,generate(q,preview));assertEquals("SUCCEEDED",result.status());verify(provider,times(1)).call(any(),any());
        when(policy.fullGroqFor(EMAIL)).thenReturn(false);assertThrows(ResponseStatusException.class,()->service.preview(EMAIL,q));assertThrows(ResponseStatusException.class,()->service.generate(EMAIL,generate(q,preview)));assertEquals(1,service.list(EMAIL).size());service.delete(EMAIL,result.id(),result.revision());assertTrue(service.list(EMAIL).isEmpty());verify(provider,times(1)).call(any(),any());verifyNoInteractions(profiles,threads,featureContext);
        when(policy.fullInviteFor(EMAIL)).thenReturn(false);assertThrows(ResponseStatusException.class,()->service.list(EMAIL));
    }
    @Test void previewConsentThenCacheReuseNeverCallsTwice(){
        when(provider.call(any(),any())).thenReturn(answer());
        var request=request("Learn SQL",false);var preview=service.preview(EMAIL,request);
        assertFalse(preview.cached());verifyNoInteractions(provider,quota,profiles);
        var first=service.generate(EMAIL,generate(request,preview));assertEquals("SUCCEEDED",first.status());assertEquals("Practice SQL.",first.answer().answer());
        var next=request("Learn SQL",false);var second=service.preview(EMAIL,next);assertTrue(second.cached());
        assertTrue(service.generate(EMAIL,generate(next,second)).cacheHit());verify(provider,times(1)).call(any(),any());verify(quota,times(1)).reserve(anyString(),any());
        verify(quota).resolve(reservation,false);assertEquals(1,rows.size());
        assertFalse(rows.values().iterator().next().toString().contains("Learn SQL"));
    }
    @Test void ambiguousOutcomeAndDeleteKeepBoundedNoncontentTombstone(){
        when(provider.call(any(),any())).thenThrow(new CentralAiProvider.Unavailable(CentralAiProvider.Failure.UNKNOWN));
        var request=request("Learn SQL",false);var first=service.generate(EMAIL,generate(request,service.preview(EMAIL,request)));
        assertEquals("UNKNOWN",first.status());verify(quota).resolve(reservation,true);
        service.delete(EMAIL,first.id(),first.revision());assertTrue(service.list(EMAIL).isEmpty());assertTrue(rows.values().iterator().next().getHidden());
        var next=request("Learn SQL",false);assertEquals("UNKNOWN",service.generate(EMAIL,generate(next,service.preview(EMAIL,next))).status());
        verify(provider,times(1)).call(any(),any());
    }
    @Test void failedRegenerationRetainsLastGoodAnswerAndStaleConsentDoesNotSend(){
        when(provider.call(any(),any())).thenReturn(answer()).thenThrow(new CentralAiProvider.Unavailable(CentralAiProvider.Failure.INVALID_OUTPUT));
        var request=request("Learn SQL",false);var first=service.generate(EMAIL,generate(request,service.preview(EMAIL,request)));
        rows.values().iterator().next().setLastAttemptAt(Instant.now().minusSeconds(61));
        var regen=request("Learn SQL",true);var preview=service.preview(EMAIL,regen);
        var failed=service.generate(EMAIL,generate(regen,preview));assertEquals("FAILED",failed.status());assertEquals(first.answer(),failed.answer());
        var changed=request("Different topic",false);assertThrows(ResponseStatusException.class,()->service.generate(EMAIL,generate(changed,preview)));
        verify(provider,times(2)).call(any(),any());
    }
    private static AiCopilotProtocol.GenerateRequest v2Generate(AiCopilotProtocol.PreviewRequest r,CentralAiService.Preview p){
        return new AiCopilotProtocol.GenerateRequest(r.operationId(),r.question(),r.language(),r.includeProfile(),r.regenerate(),p.previewToken(),true,true,r.feature(),r.includeFeatureContext(),r.referenceId(),r.referenceRevision(),r.priorResultId(),r.priorRevision(),r.priorSummary());
    }
    @Test void continuationReadOnlyHistoricalV1AndExactPriorRevision(){
        when(provider.call(any(),any())).thenReturn(answer());
        var old=request("Learn SQL",false);var previous=service.generate(EMAIL,generate(old,service.preview(EMAIL,old)));
        var saved=rows.values().iterator().next();saved.setFeature(null); // actual legacy row shape
        assertEquals("COPILOT",service.list(EMAIL).get(0).feature());assertEquals("copilot-safe-v1",service.list(EMAIL).get(0).promptVersion());
        var follow=new AiCopilotProtocol.PreviewRequest(UUID.randomUUID().toString(),"What next?","ENGLISH",false,false,"COPILOT",false,null,null,previous.id(),previous.revision(),"Focus on joins");
        var preview=service.preview(EMAIL,follow);
        assertTrue(preview.userPayload().contains("Practice SQL."));assertTrue(preview.userPayload().contains("Focus on joins"));assertFalse(preview.userPayload().contains(previous.id()));
        saved.setRevision(previous.revision()+1);
        assertEquals(409,assertThrows(ResponseStatusException.class,()->service.generate(EMAIL,v2Generate(follow,preview))).getStatusCode().value());
        verify(provider,times(1)).call(any(),any());
        var fresh=new AiCopilotProtocol.PreviewRequest(UUID.randomUUID().toString(),"What next?","ENGLISH",false,false,"COPILOT",false,null,null,previous.id(),saved.getRevision(),"Focus on joins");
        var result=service.generate(EMAIL,v2Generate(fresh,service.preview(EMAIL,fresh)));
        assertEquals("copilot-safe-v2",result.promptVersion());assertEquals("COPILOT",result.feature());assertEquals(2,service.list(EMAIL).size());
        verify(provider,times(2)).call(any(),any());
        OwnerTestContext.clear();var other=User.builder().id("other").email("other@example.test").isActive(true).authVersion(0L).ownershipSchema(1).build();OwnerTestContext.bind(other);
        assertEquals(404,assertThrows(ResponseStatusException.class,()->service.preview(other.getEmail(),fresh)).getStatusCode().value());
    }
    @Test void changedExplicitFeatureContextInvalidatesConsentBeforeQuotaOrProvider(){
        var req=new AiCopilotProtocol.PreviewRequest(UUID.randomUUID().toString(),"Explain current plan","ENGLISH",false,false,"HOME",true,null,null,null,null,null);
        when(featureContext.build(any(),any())).thenReturn(Map.of("status","AVAILABLE","count",1)).thenReturn(Map.of("status","AVAILABLE","count",2));
        var preview=service.preview(EMAIL,req);
        assertThrows(ResponseStatusException.class,()->service.generate(EMAIL,v2Generate(req,preview)));
        verifyNoInteractions(quota,provider);
    }
    @Test void strictOwnerAndQuotaFailureNoProvider(){
        when(quota.reserve(anyString(),any())).thenThrow(new ResponseStatusException(org.springframework.http.HttpStatus.TOO_MANY_REQUESTS,"Synthetic quota"));
        var request=request("Learn SQL",false);var preview=service.preview(EMAIL,request);
        assertEquals(429,assertThrows(ResponseStatusException.class,()->service.generate(EMAIL,generate(request,preview))).getStatusCode().value());
        verifyNoInteractions(provider);var result=service.list(EMAIL).get(0);assertEquals("FAILED",result.status());
        OwnerTestContext.clear();var other=User.builder().id("other").email("other@example.test").isActive(true).authVersion(0L).ownershipSchema(1).build();
        OwnerTestContext.bind(other);when(users.findById("other")).thenReturn(Optional.of(other));
        assertTrue(service.list(other.getEmail()).isEmpty());assertEquals(404,assertThrows(ResponseStatusException.class,()->service.delete(other.getEmail(),result.id(),result.revision())).getStatusCode().value());
    }
    @Test void threadPreviewBindsExactOrderedLocalReferencesAndNoAutomaticSend(){
        String threadId=UUID.randomUUID().toString(),operation=UUID.randomUUID().toString(),result=UUID.randomUUID().toString();
        var req=new AiCopilotProtocol.PreviewRequest(operation,"What next?","ENGLISH",false,false,"COPILOT",false,null,null,null,null,null,null,threadId,2L,"Continue the plan");
        var before=Map.<String,Object>of("orderedHistoricalAnswers",List.of(Map.of("historicalAiAnswerExcerpt","Practice joins.","excerptTruncated",false,"historicalFeature","COPILOT")),"studentConfirmedSummary","Continue the plan","_localThreadRefs",List.of(Map.of("resultId",result,"revision",1)));
        var after=new LinkedHashMap<>(before);after.put("_localThreadRefs",List.of(Map.of("resultId",result,"revision",2)));
        when(threads.context(any(),eq(threadId),eq(2L),eq("Continue the plan"))).thenReturn(before).thenReturn(after);
        var preview=service.preview(EMAIL,req);assertTrue(preview.userPayload().contains("Practice joins."));assertFalse(preview.userPayload().contains(result));assertFalse(preview.userPayload().contains(threadId));verifyNoInteractions(provider,quota);
        var generate=new AiCopilotProtocol.GenerateRequest(operation,req.question(),req.language(),false,false,preview.previewToken(),true,true,req.feature(),false,null,null,null,null,null,null,threadId,2L,"Continue the plan");
        assertThrows(ResponseStatusException.class,()->service.generate(EMAIL,generate));verifyNoInteractions(provider,quota);
        assertThrows(ResponseStatusException.class,()->AiCopilotProtocol.input(new AiCopilotProtocol.PreviewRequest(operation,"Ask","ENGLISH",false,false,"COPILOT",false,null,null,result,1L,"Singular",null,threadId,2L,"Thread")));
    }
    @Test void oversizedThreadRejectedBeforeLeaseQuotaOrProvider(){
        String thread=UUID.randomUUID().toString(),operation=UUID.randomUUID().toString();
        var req=new AiCopilotProtocol.PreviewRequest(operation,"Next?","MIXED",false,false,"COPILOT",false,null,null,null,null,null,null,thread,1L,"Continue");
        var large=Map.<String,Object>of("orderedHistoricalAnswers",List.of("అ".repeat(1000)),"studentConfirmedSummary","Continue","_localThreadRefs",List.of());
        when(threads.context(any(),eq(thread),eq(1L),eq("Continue"))).thenReturn(large);
        assertEquals(413,assertThrows(ResponseStatusException.class,()->service.preview(EMAIL,req)).getStatusCode().value());
        var generate=new AiCopilotProtocol.GenerateRequest(operation,req.question(),req.language(),false,false,"invalid",true,true,req.feature(),false,null,null,null,null,null,null,thread,1L,"Continue");
        assertEquals(413,assertThrows(ResponseStatusException.class,()->service.generate(EMAIL,generate)).getStatusCode().value());
        assertTrue(rows.isEmpty());verifyNoInteractions(provider,quota);
    }
}
