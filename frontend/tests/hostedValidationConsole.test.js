import test from "node:test";
import assert from "node:assert/strict";
import {readFileSync} from "node:fs";
import {fixedAiRequest,GITHUB,REPOSITORY,SEARCH,VALIDATION_ACCESS,VALIDATION_QUESTION,validAccess,validCapabilities,validPreview,validationRequest,ValidationRequestError} from "../src/pages/hostedValidationClient.js";
const access="ab".repeat(32);
const uuid="6fa33b1d-70fd-4c91-89b8-7f8411b1c952";
const expiry="2030-01-01T00:00:00Z";
test("capabilities require the exact provider in the selected mode",()=>{
 assert.equal(validAccess(access),true);assert.equal(validAccess(access.toUpperCase()),false);
 for(const provider of ["jsearch","github","groq"])assert.equal(validCapabilities({mode:"integration",provider,account:"fixture@example.test",expiresAt:expiry}),true);
 assert.equal(validCapabilities({mode:"mail",provider:"mail",account:"test@example.org",expiresAt:expiry}),true);
 assert.equal(validCapabilities({mode:"mail",provider:"groq",account:"x@example.test",expiresAt:expiry}),false);
 assert.equal(validCapabilities({mode:"integration",provider:"mail",account:"x@example.test",expiresAt:expiry}),false);
});
test("only fixed integration fixtures are available",()=>{
 assert.deepEqual(SEARCH,{role:"Software Engineer",city:"India",workMode:"",employmentType:"",experience:"",dreamCompany:""});
 assert.deepEqual(GITHUB,{repositoryUrl:REPOSITORY,refresh:false,projectId:null,inspectSource:true,inspectArchive:true});
 assert.deepEqual(fixedAiRequest(uuid),{operationId:uuid,question:VALIDATION_QUESTION,language:"ENGLISH",includeProfile:false,regenerate:false});
 assert.throws(()=>fixedAiRequest("wrong"));
});
test("exact preview required, no profile or selected history",()=>{
 const request=fixedAiRequest(uuid), preview={...request,previewToken:"opaque",systemInstruction:"system",userPayload:"question",includeFeatureContext:false,feature:"COPILOT",expiresAt:expiry};
 assert.equal(validPreview(preview,request),true);
 for(const change of [{operationId:"other"},{question:"different"},{includeProfile:true},{regenerate:true},{includeFeatureContext:true},{priorResultId:"private"},{referenceId:"record"},{threadId:"private"},{feature:"INTERVIEW"}])assert.equal(validPreview({...preview,...change},request),false);
});
test("known same-origin endpoints, unsafe actions freshly obtain CSRF, no retries or redirects",async()=>{
 const calls=[];
 const fake=async(path,options)=>{
   calls.push({path,options});return {ok:true,status:200,json:async()=>path.endsWith("/csrf")?{headerName:"X-CSRF-TOKEN",token:"opaque-csrf"}:{jobs:[]}};
 };
 await validationRequest(access,"jobs",SEARCH,fake);
 await validationRequest(access,"jobs",SEARCH,fake);
 assert.deepEqual(calls.map(c=>c.path),["/api/auth/csrf","/api/jobs/search","/api/auth/csrf","/api/jobs/search"]);
 for(const {path,options} of calls){
   assert.ok(path.startsWith("/api/"));assert.equal(options.credentials,"same-origin");assert.equal(options.redirect,"error");assert.equal(options.cache,"no-store");assert.equal(options.headers[VALIDATION_ACCESS],access);
   if(options.method==="POST"){assert.equal(options.headers["X-CSRF-TOKEN"],"opaque-csrf");assert.deepEqual(JSON.parse(options.body),SEARCH);}
 }
 await assert.rejects(validationRequest(access,"https://outside.example/api",{},fake),ValidationRequestError);
 assert.equal(calls.length,4);
 await assert.rejects(validationRequest("wrong","jobs",SEARCH,fake),ValidationRequestError);
 assert.equal(calls.length,4);
});
test("CSRF rejection stops before the unsafe action; HTTP failure never reads a raw body",async()=>{
 let calls=0;
 await assert.rejects(validationRequest(access,"jobs",SEARCH,async()=>{calls++;return {ok:true,status:200,json:async()=>({headerName:"X-Other",token:"x"})}}),ValidationRequestError);
 assert.equal(calls,1);
 await assert.rejects(validationRequest(access,"capabilities",undefined,async()=>({ok:false,status:403,json:()=>{throw new Error("must not read")}})),e=>e.status===403);
});
test("console path bypass is exact and console has no automatic API request, storage, or raw HTML",()=>{
 const app=readFileSync(new URL("../src/App.jsx",import.meta.url),"utf8");
 const console=readFileSync(new URL("../src/pages/HostedValidationConsole.jsx",import.meta.url),"utf8");
 assert.match(app,/window\.location\.pathname === "\/hosted-validation"/);
 for(const forbidden of [/localStorage/,/sessionStorage/,/dangerouslySetInnerHTML/,/console\.log/])assert.doesNotMatch(console,forbidden);
 for(const p of ["jsearch","github","groq"])assert.ok(console.includes('cap.provider==="'+p+'"'));
});
