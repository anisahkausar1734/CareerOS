import test from "node:test";
import assert from "node:assert/strict";
import {readFileSync} from "node:fs";
import {aiRequestPayload,contextFreePreview,aiGenerationPayload,ACTIVE_AI_MODEL} from "../src/utils/centralAiUi.js";
const src=path=>readFileSync(new URL("../src/"+path,import.meta.url),"utf8");
const request=aiRequestPayload({operationId:"6fa33b1d-70fd-4c91-89b8-7f8411b1c952",question:"How can I learn programming?",language:"ENGLISH",includeProfile:false,regenerate:false});
const preview={...request,provider:"GroqCloud",model:ACTIVE_AI_MODEL,systemInstruction:"Synthetic system",userPayload:JSON.stringify({question:request.question,language:request.language,context:{}}),previewToken:"synthetic-preview-token",expiresAt:"2099-01-01T00:00:00Z",cached:false,feature:"COPILOT",includeFeatureContext:false};
test("full context-free preview rejects private or extra context even with correct echo",()=>{
 assert.equal(contextFreePreview(preview,request),true);
 for(const change of [{context:{profile:"private"}},{featureContext:{}},{selectedConversation:{}},{language:"HINDI"},{question:"Different"}])assert.equal(contextFreePreview({...preview,userPayload:JSON.stringify({question:request.question,language:request.language,context:{},...change})},request),false);
 assert.equal(contextFreePreview({...preview,userPayload:"not JSON"},request),false);
 assert.equal(contextFreePreview({...preview,includeFeatureContext:true},request),false);
 assert.equal(aiGenerationPayload(preview,request,{adultConfirmed:true,consent:false}),null);
 assert.deepEqual(aiGenerationPayload(preview,request,{adultConfirmed:true,consent:true}),{...request,previewToken:preview.previewToken,adultConfirmed:true,consent:true});
});
test("provider controls check separate server capabilities and explicit per-attempt consent",()=>{
 const config=src("config/apiOrigin.js"),job=src("components/jobs/OpportunityPage.jsx"),project=src("pages/ProjectIntelligence/ProjectIntelligencePage.jsx"),ai=src("components/copilot/FullInviteAiWorkspace.jsx");
 for(const id of ["provider-github","provider-jsearch","provider-groq","provider-groq-history"])assert.ok(config.includes('"'+id+'"'));
 assert.match(job,/hostedFeatureUnavailable\("provider-jsearch"\)/);assert.match(job,/"X-CareerOS-Provider-Consent":"jsearch"/);assert.match(job,/providerConsent===exactSearch/);
 assert.match(project,/hostedFeatureUnavailable\("provider-github"\)/);assert.match(project,/"X-CareerOS-Provider-Consent":"github"/);assert.match(project,/permission===key/);
 assert.match(ai,/hostedFeatureUnavailable\("provider-groq"\)/);assert.match(ai,/hostedFeatureUnavailable\("provider-groq-history"\)/);
 assert.match(ai,/includeProfile:false,regenerate:false/);assert.doesNotMatch(ai,/\/threads|localStorage|sessionStorage|X-CareerOS-Provider-Consent/);
});
