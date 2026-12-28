import test from 'node:test';
import assert from 'node:assert/strict';
import {AI_V2_FEATURES,aiPriorSummaryError,aiRequestPayload,validAiPreview,aiGenerationPayload,validAiResult} from '../src/utils/centralAiUi.js';
const base={operationId:'12345678-1234-4abc-8abc-123456789abc',question:'Explain what I should practice.',language:'ENGLISH',includeProfile:false,regenerate:false}, prior='12345678-1234-4abc-8abc-123456789abd';
const extended={...base,feature:'TRACKER',includeFeatureContext:true,referenceId:'tracker-1',referenceRevision:0,priorResultId:prior,priorRevision:1,priorSummary:'Prior answer suggested testing and debugging.'};
const previewFor=p=>({...p,provider:'GroqCloud',model:'openai/gpt-oss-20b',systemInstruction:'Synthetic instructions',userPayload:'Exact synthetic payload',previewToken:'signed-opaque-preview-token',expiresAt:'2099-01-01T00:00:00Z',cached:false});
test('new context scope explicit and null references while old request unchanged',()=>{
 assert.deepEqual(AI_V2_FEATURES,['COPILOT','SKILL_GAP','ROADMAP','HOME','INTERVIEW','TRACKER']);assert.deepEqual(aiRequestPayload(base),base);
 assert.deepEqual(aiRequestPayload({...base,feature:'SKILL_GAP',includeFeatureContext:false}),{...base,feature:'SKILL_GAP',includeFeatureContext:false,referenceId:null,referenceRevision:null,priorResultId:null,priorRevision:null,priorSummary:null});
 assert.equal(aiRequestPayload({...base,feature:'RESUME',includeFeatureContext:false}),null);assert.equal(aiRequestPayload({...base,includeFeatureContext:true}),null);assert.equal(aiRequestPayload({...base,feature:'HOME'}),null);
});
test('selected references must bind allowed feature exact owner-id-shaped reference and revision',()=>{
 assert.ok(aiRequestPayload(extended));for(const changes of [{feature:'HOME'},{includeFeatureContext:false},{referenceRevision:null},{referenceId:'../other'},{referenceRevision:-1},{referenceRevision:1.5},{referenceId:null}])assert.equal(aiRequestPayload({...extended,...changes}),null);
 assert.equal(aiRequestPayload({...extended,referenceId:null,referenceRevision:null}),null);assert.equal(aiRequestPayload({...extended,feature:'INTERVIEW'}),null);assert.ok(aiRequestPayload({...extended,feature:'INTERVIEW',referenceId:prior,referenceRevision:1}));
});
test('prior reference and summary all explicit, bound, no hidden drafting or identifier copy',()=>{
 assert.equal(aiRequestPayload({...extended,priorSummary:null}),null);assert.equal(aiRequestPayload({...extended,priorRevision:0}),null);assert.equal(aiRequestPayload({...extended,priorResultId:'foreign-shaped-invalid'}),null);
 for(const summary of ['', 'x'.repeat(401),'Name: Fictional', 'passport number', 'contact private@example.test','https://example.test','<img src=x>', 'one\ntwo\nthree\nfour\nfive\nsix'])assert.ok(aiPriorSummaryError(summary));
 assert.equal(aiPriorSummaryError('Java और SQL में अंतर समझाएँ'), '');assert.equal(aiRequestPayload({...extended,priorSummary:'  Existing\r\nsummary  '}).priorSummary,'Existing\nsummary');
});
test('preview binds every v2 field including null optional and no stale feature/reference consent',()=>{
 const p=aiRequestPayload(extended),preview=previewFor(p);assert.ok(validAiPreview(preview,p));
 for(const changes of [{feature:'INTERVIEW'},{includeFeatureContext:false},{referenceId:'other'},{referenceRevision:1},{priorResultId:base.operationId},{priorRevision:2},{priorSummary:'Changed summary'}])assert.equal(validAiPreview({...preview,...changes},p),false);
 assert.equal(aiGenerationPayload(preview,p,{adultConfirmed:true,consent:false}),null);
 assert.deepEqual(aiGenerationPayload(preview,p,{adultConfirmed:true,consent:true}),{...p,previewToken:preview.previewToken,adultConfirmed:true,consent:true});
 const none=aiRequestPayload({...base,feature:'HOME',includeFeatureContext:false}),nonePreview=previewFor(none);assert.ok(validAiPreview(nonePreview,none));assert.equal(validAiPreview({...nonePreview,referenceRevision:0},none),false);
 assert.equal(validAiPreview(preview,base),false);assert.ok(validAiPreview(previewFor({...base,feature:'COPILOT',includeFeatureContext:false,referenceId:null,referenceRevision:null,priorResultId:null,priorRevision:null,priorSummary:null}),base));
});
test('result feature and prompt version known paired, legacy still valid',()=>{
 const result={id:prior,revision:2,status:'SUCCEEDED',provider:'GroqCloud',model:'openai/gpt-oss-20b',generatedAt:'2026-12-27T00:00:00Z',updatedAt:'2026-12-27T00:00:00Z',answer:{answer:'Synthetic response',nextSteps:[],uncertainties:[]},cacheHit:false,message:''};
 assert.ok(validAiResult(result));assert.ok(validAiResult({...result,feature:'ROADMAP',promptVersion:'copilot-safe-v2'}));assert.equal(validAiResult({...result,feature:'RESUME',promptVersion:'copilot-safe-v2'}),false);assert.equal(validAiResult({...result,feature:'HOME'}),false);assert.equal(validAiResult({...result,feature:'HOME',promptVersion:'unsafe <script>'}),false);assert.equal(validAiResult({...result,feature:'HOME',promptVersion:'copilot-safe-v1'}),false);assert.ok(validAiResult({...result,feature:'COPILOT',promptVersion:'copilot-safe-v1'}));
});
