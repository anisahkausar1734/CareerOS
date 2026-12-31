import test from "node:test";
import assert from "node:assert/strict";
import {readFileSync} from "node:fs";
import {betaRequest,betaProfile,BETA_FEATURES,BETA_QUESTIONS,validBetaStatus,safeExternalLink,BetaError} from "../src/pages/betaClient.js";
test("server capability is required, exact feature keys and explicit expiry",()=>{
 const s={enabled:true,expiresAt:"2030-01-01T00:00:00Z",privacyVersion:"beta-v1",contact:"operator@example.test",features:BETA_FEATURES};
 assert.equal(validBetaStatus(s),true);
 assert.equal(validBetaStatus({...s,enabled:false}),false);
 assert.equal(validBetaStatus({...s,expiresAt:"invalid"}),false);
 assert.equal(validBetaStatus({...s,privacyVersion:""}),false);
 assert.equal(validBetaStatus({...s,features:null}),false);
});
test("profile payload excludes personal details, identifiers and arbitrary extras",()=>{
 const form={branch:"Computer Science / IT",currentYear:"3rd Year",graduationYear:"2028",dreamRole:"Backend Engineer",nextGoal:"LEARN_SKILLS",weeklyHours:"0",skills:"Python, SQL",email:"private@example.test",phoneNumber:"1111111111",studentId:"identifier",fullName:"private",collegeName:"school",hasResume:true,interests:["private"]};
 assert.deepEqual(betaProfile(form),{fullName:"Beta student",degree:"B.Tech",branch:"Computer Science / IT",currentYear:"3rd Year",graduationYear:2028,dreamRole:"Backend Engineer",exploring:false,nextGoal:"LEARN_SKILLS",weeklyHours:0,skills:["Python","SQL"]});
});
test("same-origin own-record paths and fresh CSRF, no arbitrary URL or retry",async()=>{
 const calls=[];
 const fetcher=async(path,options)=>{calls.push({path,options});return {ok:true,status:200,json:async()=>path.endsWith("/csrf")?{headerName:"X-CSRF-TOKEN",token:"fixture-token"}:{}};};
 await betaRequest("loadProfile",{fetcher,email:"unused@example.test"});
 await betaRequest("updateProfile",{fetcher,body:{skills:[]}});
 assert.deepEqual(calls.map(x=>x.path),["/api/beta/profile","/api/auth/csrf","/api/beta/profile"]);
 for(const x of calls){assert.equal(x.options.credentials,"same-origin");assert.equal(x.options.redirect,"error");assert.equal(x.options.cache,"no-store");}
 assert.equal(calls[2].options.headers["X-CSRF-TOKEN"],"fixture-token");assert.equal(calls[2].options.method,"PUT");
 await assert.rejects(betaRequest("https://outside.example",{fetcher}),BetaError);assert.equal(calls.length,3);
});
test("invalid CSRF and rejected status stop without parsing error response",async()=>{
 let calls=0;
 await assert.rejects(betaRequest("signup",{fetcher:async()=>{calls++;return {ok:true,status:200,json:async()=>({headerName:"wrong",token:"x"})};}}),BetaError);assert.equal(calls,1);
 await assert.rejects(betaRequest("status",{fetcher:async()=>({ok:false,status:403,json:()=>{throw Error("must not read")}})}),e=>e.status===403);
});
test("reviewed local Copilot only, external learning links HTTPS explicit",()=>{
 assert.deepEqual(BETA_QUESTIONS,{skills:"Which skills should I learn next?",roadmap:"What should I do next in my roadmap?"});
 assert.equal(safeExternalLink("https://developer.mozilla.org/en-US/"),"https://developer.mozilla.org/en-US/");
 for(const link of ["javascript:alert(1)","http://example.test","https://u:p@example.test"])assert.equal(safeExternalLink(link),null);
 const page=readFileSync(new URL("../src/pages/BetaWorkspace.jsx",import.meta.url),"utf8");
 assert.doesNotMatch(page,/localStorage|sessionStorage|dangerouslySetInnerHTML|api\/ai\/|api\/jobs\/|api\/project-evidence\//);
 assert.match(readFileSync(new URL("../src/App.jsx",import.meta.url),"utf8"),/pathname === "\/beta"/);
});
