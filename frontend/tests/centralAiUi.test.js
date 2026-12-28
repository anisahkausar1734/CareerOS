import test from 'node:test';
import assert from 'node:assert/strict';
import {aiQuestionError,aiRequestPayload,validAiStatus,validAiPreview,aiGenerationPayload,validAiResult,aiErrorMessage} from '../src/utils/centralAiUi.js';
const request={operationId:'12345678-1234-4abc-8abc-123456789abc',question:'  Explain APIs\r\nSimply  ',language:'ENGLISH',includeProfile:false,regenerate:false};
const future='2099-01-01T00:00:00Z',time='2026-12-27T00:00:00Z';
const payload=aiRequestPayload(request),preview={...payload,provider:'GroqCloud',model:'openai/gpt-oss-20b',systemInstruction:'Synthetic instructions',userPayload:'Exact synthetic payload',previewToken:'signed-opaque-preview-token',expiresAt:future,cached:false};
const result={id:request.operationId,revision:1,status:'SUCCEEDED',provider:'GroqCloud',model:'openai/gpt-oss-20b',generatedAt:time,updatedAt:time,answer:{answer:'Synthetic response',nextSteps:['Review a concept'],uncertainties:[]},cacheHit:false,message:''};
test('question normalized only whitespace/newlines, ordinary mixed-language allowed',()=>{assert.equal(payload.question,'Explain APIs\nSimply');for(const q of ['Java क्या है?','SQL అంటే ఏమిటి?','How does C++ memory work?','What is 2 + 3?'])assert.equal(aiQuestionError(q),'');assert.ok(aiQuestionError('a'.repeat(801)));assert.ok(aiQuestionError('x\u0000'));assert.ok(aiQuestionError(''));});
test('obvious contacts and links blocked without claiming full detection',()=>{for(const q of ['Email private@example.test','Phone +91 98765 43210','https://example.test/resume','www.example.test','my number １２３４５６７８９０'])assert.ok(aiQuestionError(q));assert.ok(aiQuestionError('foo\u202e bar'));});
test('only exact request fields and valid UUID language/flags',()=>{assert.deepEqual(Object.keys(aiRequestPayload({...request,email:'private@example.test'})),['operationId','question','language','includeProfile','regenerate']);for(const changes of [{operationId:'invalid'},{language:'UNKNOWN'},{includeProfile:'false'},{regenerate:1}])assert.equal(aiRequestPayload({...request,...changes}),null);});
test('status requires known provider, disabled model nullable, safe shape',()=>{const value={enabled:false,provider:'GroqCloud',model:null,message:'Unavailable',retainedLimit:10};assert.equal(validAiStatus(value),true);assert.equal(validAiStatus({...value,enabled:true}),false);assert.equal(validAiStatus({...value,enabled:true,model:'openai/gpt-oss-20b'}),true);assert.equal(validAiStatus({...value,provider:'Other'}),false);});
test('preview must bind question language inclusion regenerate id; no consent/no expired generation',()=>{assert.equal(validAiPreview(preview,payload),true);for(const changes of [{question:'Another question'},{language:'HINDI'},{includeProfile:true},{regenerate:true},{operationId:'12345678-1234-4abc-8abc-123456789abd'}])assert.equal(validAiPreview(preview,{...payload,...changes}),false);assert.equal(aiGenerationPayload(preview,payload),null);assert.equal(aiGenerationPayload(preview,payload,{adultConfirmed:true,consent:false}),null);assert.equal(aiGenerationPayload({...preview,expiresAt:time},payload,{adultConfirmed:true,consent:true}),null);assert.deepEqual(aiGenerationPayload(preview,payload,{adultConfirmed:true,consent:true}),{...payload,previewToken:preview.previewToken,adultConfirmed:true,consent:true});});
test('invalid or missing provider response rejected; failed preserves prior content only if valid',()=>{assert.equal(validAiResult(result),true);assert.equal(validAiResult({...result,answer:null}),false);assert.equal(validAiResult({...result,status:'FAILED',answer:null,generatedAt:null}),true);assert.equal(validAiResult({...result,status:'FAILED'}),true);assert.equal(validAiResult({...result,answer:{answer:'ok',nextSteps:'invalid',uncertainties:[]}}),false);assert.equal(validAiResult({...result,revision:0}),false);});
test('error mapping never copies raw provider or private response',()=>{const error={response:{status:429,data:{message:'SECRET_KEY'}}};assert.match(aiErrorMessage(error),/request limit/);assert.ok(!aiErrorMessage(error).includes('SECRET'));assert.ok(!aiErrorMessage(new Error('SECRET')).includes('SECRET'));});

test('only the reviewed active model is accepted for availability and preview; historical model labels remain readable',()=>{
 const active={enabled:true,provider:'GroqCloud',model:'openai/gpt-oss-20b',message:'Available',retainedLimit:10};
 assert.equal(validAiStatus(active),true);
 assert.equal(validAiStatus({...active,model:'other-model'}),false);
 assert.equal(validAiStatus({...active,enabled:false}),false);
 assert.equal(validAiStatus({...active,enabled:false,model:null}),true);
 assert.equal(validAiPreview({...preview,model:'other-model'},payload),false);
 assert.equal(aiGenerationPayload({...preview,model:'other-model'},payload,{adultConfirmed:true,consent:true}),null);
 assert.equal(validAiResult({...result,model:'previous-saved-model'}),true);
});
test('oversized request error is actionable and never reveals raw server details',()=>{
 const message=aiErrorMessage({response:{status:413,data:{message:'sensitive fixture'}}});
 assert.match(message,/exceeds the allowed size/);
 assert.match(message,/fresh preview/);
 assert.doesNotMatch(message,/sensitive fixture/);
});
