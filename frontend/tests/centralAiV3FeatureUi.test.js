import test from "node:test";
import assert from "node:assert/strict";
import {AI_FEATURES,AI_V2_FEATURES,AI_V3_FEATURES,validAiReferenceVersion,aiRequestPayload,validAiPreview,aiGenerationPayload,validAiResult} from "../src/utils/centralAiUi.js";
import {aiFeaturePath,aiOwnedReferences,exactAiReference,aiReferenceKey,aiContextFeature,aiRecordFeature} from "../src/utils/aiFeatureUi.js";
const base={operationId:"12345678-1234-4abc-8abc-123456789abc",question:"How should I explain my work?",language:"ENGLISH",includeProfile:false,regenerate:false};
const id="f01a0265-8d2c-4bbd-96b4-bf02d7ac1abb",version="2026-12-27T09:00:00.123456789";
const selected={...base,feature:"RESUME_CENTER",includeFeatureContext:true,referenceId:"PRIMARY",referenceRevision:null,referenceVersion:version,priorResultId:null,priorRevision:null,priorSummary:null};
const previewFor=p=>({...p,provider:"GroqCloud",model:"openai/gpt-oss-20b",systemInstruction:"Synthetic instructions",userPayload:"Exact synthetic payload",previewToken:"signed-opaque-preview-token",expiresAt:"2099-01-01T00:00:00Z",cached:false});
test("all eight approved v3 scopes carry enum-only links, no private IDs",()=>{
 assert.equal(AI_FEATURES.length,15);assert.equal(AI_V2_FEATURES.length,6);assert.equal(AI_V3_FEATURES.length,9);
 for(const f of AI_V3_FEATURES)assert.equal(aiFeaturePath(f),"/copilot?tab=guidance&aiFeature="+f);
 assert.equal(aiFeaturePath("RESUME_CENTER&referenceId=private"),null);
 assert.equal(aiContextFeature("RESUME_CREATE"),false);assert.equal(aiRecordFeature("RESUME_CENTER"),true);assert.equal(aiRecordFeature("PROJECT_INTELLIGENCE"),true);
});
test("timestamp exact local spelling preserved, rejects malformed/UTC/invalid dates",()=>{
 for(const s of ["2026-12-27T09:00","2026-12-27T09:00:00",version,"2024-02-29T00:00"])assert.equal(validAiReferenceVersion(s),true,s);
 for(const s of ["2026-02-29T09:00","2026-12-27T09:00Z","2026-12-27T25:00","2026-13-01T09:00","2026-04-31T09:00","2026-12-27T09:01:00+05:30"])assert.equal(validAiReferenceVersion(s),false,s);
});
test("exact selected version only, generic scopes no module context",()=>{
 assert.deepEqual(aiRequestPayload(selected),selected);
 assert.ok(aiRequestPayload({...selected,feature:"RESUME_REFINEMENT",referenceId:id}));
 assert.ok(aiRequestPayload({...selected,feature:"PROJECT_INTELLIGENCE",referenceId:"project-own"}));
 for(const patch of [{referenceVersion:null},{referenceRevision:1},{referenceId:"foreign-invalid"},{includeFeatureContext:false},{referenceVersion:version+"Z"}])assert.equal(aiRequestPayload({...selected,...patch}),null);
 for(const feature of ["RESUME_CREATE","JOBS","INTERNSHIPS","OPPORTUNITY_ANALYZE","EXPLORER"]){
  assert.equal(aiRequestPayload({...selected,feature}),null);
  const p=aiRequestPayload({...base,feature,includeFeatureContext:false});assert.ok(p);assert.equal(p.referenceVersion,null);assert.equal(p.referenceId,null);
 }
 assert.equal(Object.hasOwn(aiRequestPayload({...base,feature:"TRACKER",includeFeatureContext:false,referenceVersion:null}),"referenceVersion"),false);
});
test("preview exact original version and prior consent cannot be altered",()=>{
 const p=aiRequestPayload(selected),preview=previewFor(p);
 assert.ok(validAiPreview(preview,p));assert.equal(validAiPreview({...preview,referenceVersion:"2026-12-27T09:00"},p),false);
 assert.equal(validAiPreview({...preview,referenceId:id},p),false);
 assert.equal(aiGenerationPayload(preview,p,{adultConfirmed:true,consent:false}),null);
 assert.ok(aiGenerationPayload(preview,p,{adultConfirmed:true,consent:true}));
 const old=aiRequestPayload({...base,feature:"COPILOT",includeFeatureContext:false});assert.ok(validAiPreview({...previewFor(old),referenceVersion:null},old));assert.equal(validAiPreview({...previewFor(old),referenceVersion:version},old),false);
});
test("only exact owner metadata version choices; raw files, descriptions not carried",()=>{
 const choices=aiOwnedReferences("RESUME_REFINEMENT",{primary:{resumeFileName:"private.pdf",uploadedAt:version,rawText:"SECRET"},portfolio:[{recordId:id,uploadedAt:"2026-12-25T10:00",fileName:"saved.pdf",rawText:"SECRET"}]});
 assert.equal(choices.length,2);assert.equal(choices[0].id,"PRIMARY");assert.equal(exactAiReference(choices,"PRIMARY",null,version),choices[0]);assert.equal(exactAiReference(choices,"PRIMARY",null,"2026-12-27T09:00"),null);assert.equal(JSON.stringify(choices).includes("SECRET"),false);
 const projects=aiOwnedReferences("PROJECT_INTELLIGENCE",[{id:"own",projectName:"Example",updatedAt:version,description:"SECRET"},{id:"missing-version",projectName:"Unknown"}]);
 assert.deepEqual(projects,[{id:"own",version,label:"Example"}]);assert.equal(aiReferenceKey(projects[0]),JSON.stringify(["own",version]));
});
test("V3 result pairing exact; legacy remains readable",()=>{
 const result={id,revision:1,status:"SUCCEEDED",provider:"GroqCloud",model:"openai/gpt-oss-20b",generatedAt:"2026-12-27T00:00:00Z",updatedAt:"2026-12-27T00:00:00Z",answer:{answer:"Synthetic",nextSteps:[],uncertainties:[]},cacheHit:false,message:""};
 assert.ok(validAiResult(result));assert.ok(validAiResult({...result,feature:"COPILOT",promptVersion:"copilot-safe-v1"}));assert.ok(validAiResult({...result,feature:"HOME",promptVersion:"copilot-safe-v2"}));assert.ok(validAiResult({...result,feature:"RESUME_CENTER",promptVersion:"copilot-safe-v3"}));
 assert.equal(validAiResult({...result,feature:"RESUME_CENTER",promptVersion:"copilot-safe-v2"}),false);assert.equal(validAiResult({...result,feature:"HOME",promptVersion:"copilot-safe-v3"}),false);
});

test("Career Progress uses only opt-in current aggregate; no selected role, dates or snapshot ID can become a reference",()=>{
 const req=aiRequestPayload({...base,feature:"PROGRESS",includeFeatureContext:true});
 assert.ok(req);assert.equal(req.referenceId,null);assert.equal(req.referenceRevision,null);assert.equal(req.referenceVersion,null);
 assert.ok(aiRequestPayload({...base,feature:"PROGRESS",includeFeatureContext:false}));
 for(const patch of [{referenceId:id},{referenceRevision:2},{referenceVersion:version}])assert.equal(aiRequestPayload({...base,feature:"PROGRESS",includeFeatureContext:true,...patch}),null);
 assert.ok(validAiPreview(previewFor(req),req));
 assert.equal(Object.hasOwn(req,"role"),false);assert.equal(Object.hasOwn(req,"period"),false);
});
