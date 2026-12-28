import test from "node:test";
import assert from "node:assert/strict";
import {getAccount,setAccount} from "../src/services/session.js";
import {normalizeOpportunityHandoff,openOpportunityHandoff,peekOpportunityHandoff,takeOpportunityHandoff,opportunityRefinementContext,getOpportunitySessionRevision} from "../src/utils/opportunityHandoff.js";
const own={email:"owner@example.test"};
const listing={title:"Backend Engineer",company:"Fictional Company",type:"Industry internship",text:"Java OR Python\nSQL required",source:"manual",link:"https://example.test/jobs/1"};
function open(destination,input=listing,account=getAccount()){
 let call=null;const ok=openOpportunityHandoff((...args)=>{call=args;},destination,input,account);return {ok,call,id:call?.[1]?.state?.opportunityHandoffId};
}
test("manual inputs are bounded, named fields only and title never becomes unsupported analysis role",()=>{
 assert.equal(normalizeOpportunityHandoff({...listing,title:"Mechanical Engineer",profile:{skills:["private"]}}).reviewRole,"");
 assert.equal(normalizeOpportunityHandoff(listing).reviewRole,"Backend Engineer");
 assert.equal(normalizeOpportunityHandoff({...listing,role:"AI/ML Engineer"}).reviewRole,"AI/ML Engineer");
 for(const input of [{...listing,source:"provider"},{...listing,text:"x".repeat(5001)},{...listing,link:"javascript:alert(1)"},{...listing,title:"bad\u0000title"},{...listing,type:"made up"},{...listing,company:52}])assert.equal(normalizeOpportunityHandoff(input),null);
 assert.equal(normalizeOpportunityHandoff({...listing,title:"x".repeat(140)}).role,"");
 assert.equal(Object.hasOwn(normalizeOpportunityHandoff({...listing,profile:{private:true}}),"profile"),false);
});
test("route state contains only opaque marker, destination explicit, one-time consumption",()=>{
 setAccount(own);const result=open("analysis");assert.equal(result.ok,true);assert.equal(result.call[0],"/resume-center?view=details");assert.deepEqual(Object.keys(result.call[1].state),["opportunityHandoffId"]);
 assert.equal(JSON.stringify(result.call).includes(listing.text),false);assert.equal(JSON.stringify(result.call).includes(own.email),false);
 assert.equal(peekOpportunityHandoff(own,"refinement",result.id),null);assert.equal(peekOpportunityHandoff(own,"analysis","forged"),null);
 assert.equal(peekOpportunityHandoff(own,"analysis",result.id).text,listing.text);
 assert.equal(takeOpportunityHandoff(own,"analysis",result.id).company,listing.company);assert.equal(takeOpportunityHandoff(own,"analysis",result.id),null);
});
test("new account revision (even same email), logout and superseding handoff invalidate previous context",()=>{
 setAccount(own);let first=open("analysis");setAccount({...own});assert.equal(peekOpportunityHandoff(own,"analysis",first.id),null);assert.equal(peekOpportunityHandoff(getAccount(),"analysis",first.id),null);
 assert.equal(open("analysis",listing,own).ok,false);
 first=open("analysis");const second=open("refinement");assert.equal(peekOpportunityHandoff(getAccount(),"analysis",first.id),null);
 assert.equal(peekOpportunityHandoff(getAccount(),"refinement",second.id).title,listing.title);setAccount(null);assert.equal(peekOpportunityHandoff(own,"refinement",second.id),null);
});
test("refinement receives only editable opportunity fields, no document or profile",()=>{
 setAccount(own);const result=open("refinement");assert.equal(result.call[0],"/resume-refinement");
 const context=opportunityRefinementContext(takeOpportunityHandoff(own,"refinement",result.id));
 assert.equal(context.context.jd,listing.text);assert.equal(context.context.opportunity,"Industry internship");assert.equal(context.context.role,"Backend Engineer");assert.equal(context.context.link,listing.link);assert.equal(context.context.jdSource,"manual");assert.equal(Object.hasOwn(context,"row"),false);assert.equal(Object.hasOwn(context,"data"),false);setAccount(null);
});

test("session publication of the same account object still changes revision and clears pending state",()=>{setAccount(own);const current=open("analysis"),revision=getOpportunitySessionRevision();setAccount(own);assert.equal(getOpportunitySessionRevision(),revision+1);assert.equal(peekOpportunityHandoff(own,"analysis",current.id),null);setAccount(null);});
