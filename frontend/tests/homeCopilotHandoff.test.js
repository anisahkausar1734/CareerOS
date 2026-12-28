import test from "node:test";
import assert from "node:assert/strict";
import {getAccount,setAccount} from "../src/services/session.js";
import {stageHomeCopilotQuestion,takeHomeCopilotQuestion} from "../src/utils/homeCopilotHandoff.js";
const owner={email:"owner@example.test"};
test("Home question is only a trimmed, one-use draft behind an opaque marker",()=>{
 setAccount(owner);
 const question="  What should I learn next?  ";
 const id=stageHomeCopilotQuestion(owner,question);
 assert.equal(typeof id,"string");assert.equal(id.includes(question.trim()),false);
 assert.equal(takeHomeCopilotQuestion(owner,"forged"),"");
 assert.equal(takeHomeCopilotQuestion(owner,id),question.trim());
 assert.equal(takeHomeCopilotQuestion(owner,id),"");
 setAccount(null);
});
test("rejects malformed, blank, oversized or foreign questions",()=>{
 setAccount(owner);
 for(const text of [null,{}," ","A".repeat(501),"invalid\u0000"])assert.equal(stageHomeCopilotQuestion(owner,text),null);
 assert.equal(stageHomeCopilotQuestion({email:owner.email},"question"),null);
 setAccount(null);
});
test("replacement and every session publication invalidate pending drafts",()=>{
 setAccount(owner);
 const first=stageHomeCopilotQuestion(owner,"First");
 const second=stageHomeCopilotQuestion(owner,"Second");
 assert.notEqual(first,second);
 assert.equal(takeHomeCopilotQuestion(owner,first),"");
 setAccount(owner);
 assert.equal(takeHomeCopilotQuestion(owner,second),"");
 const third=stageHomeCopilotQuestion(owner,"Third");
 setAccount({...owner});
 assert.equal(takeHomeCopilotQuestion(getAccount(),third),"");
 const fourth=stageHomeCopilotQuestion(getAccount(),"Fourth");
 setAccount(null);assert.equal(takeHomeCopilotQuestion(owner,fourth),"");
});
test("drafts expire instead of restoring from a past navigation",()=>{
 setAccount(owner);
 const now=Date.now;let time=1000;Date.now=()=>time;
 try{const id=stageHomeCopilotQuestion(owner,"A question");time+=60001;assert.equal(takeHomeCopilotQuestion(owner,id),"");}
 finally{Date.now=now;setAccount(null);}
});
