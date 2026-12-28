import test from "node:test";
import assert from "node:assert/strict";
import {getAccount,setAccount} from "../src/services/session.js";
import {peekOpportunityHandoff,takeOpportunityHandoff} from "../src/utils/opportunityHandoff.js";
import {normalizeTrackedOpportunity,openTrackedOpportunity,peekTrackedOpportunity,takeTrackedOpportunity,trackedManualValues,trackedContextMatches,requirementsAttachment,trackerUserRequirements,openTrackedRefinement,trackedOpportunityPurpose} from "../src/utils/trackedOpportunityHandoff.js";
const owner={email:"fictional@example.test"};
const row={id:"listing-fictional",revision:7,role:"Research Intern",company:"Fictional Lab",location:"Hyderabad",source:"College circular",opportunityType:"INTERNSHIP",listingUrl:"https://example.test/opportunity",requirements:"Mandatory: Python or Java\nCGPA at least 8.5/10",notes:"PRIVATE_NOTE",providerDescription:"UNAUTHORIZED_PROVIDER_DESCRIPTION"};
function open(rowValue=row,account=getAccount()){let call=null;const ok=openTrackedOpportunity((...args)=>{call=args;},rowValue,account);return {ok,call,id:call?.[1]?.state?.trackedOpportunityHandoffId};}
test("only bounded current tracked metadata and user-authored requirements are imported; no provider, notes or private documents",()=>{
 const value=normalizeTrackedOpportunity(row);assert.equal(value.requirements,row.requirements);assert.equal(value.expectedRevision,7);assert.equal(value.recordId,row.id);assert.equal(value.recordedSource,row.source);assert.equal(value.type,"INTERNSHIP");assert.equal(value.link,row.listingUrl);
 assert.ok(!JSON.stringify(value).includes("PRIVATE_NOTE")&&!JSON.stringify(value).includes("UNAUTHORIZED_PROVIDER_DESCRIPTION"));
 assert.equal(normalizeTrackedOpportunity({...row,requirements:undefined}).requirements,"");assert.equal(normalizeTrackedOpportunity({...row,revision:null}).expectedRevision,0);assert.equal(normalizeTrackedOpportunity({...row,opportunityType:null}).type,"UNKNOWN");
 for(const bad of [{...row,id:"../record"},{...row,revision:-1},{...row,requirements:"x".repeat(5001)},{...row,requirements:"bad\u0000data"},{...row,company:""}])assert.equal(normalizeTrackedOpportunity(bad),null);
});
test("one-time exact owner+destination marker is opaque, cannot replay or use wrong route",()=>{
 setAccount(owner);const x=open();assert.ok(x.ok);assert.equal(x.call[0],"/internships?mode=analyze");assert.deepEqual(Object.keys(x.call[1].state),["trackedOpportunityHandoffId"]);assert.ok(!JSON.stringify(x.call).includes(row.requirements)&&!JSON.stringify(x.call).includes(owner.email)&&!JSON.stringify(x.call).includes(row.id));
 assert.equal(peekTrackedOpportunity(owner,"/jobs",x.id),null);assert.equal(peekTrackedOpportunity(owner,"/internships","forged"),null);assert.equal(peekTrackedOpportunity(owner,"/internships",x.id).title,row.role);assert.equal(takeTrackedOpportunity(owner,"/internships",x.id).requirements,row.requirements);assert.equal(takeTrackedOpportunity(owner,"/internships",x.id),null);setAccount(null);
});
test("every session publication and superseding handoff invalidates older context",()=>{
 setAccount(owner);const first=open();setAccount(owner);assert.equal(peekTrackedOpportunity(owner,"/internships",first.id),null);const second=open();const third=open({...row,opportunityType:"OTHER"});assert.equal(third.call[0],"/jobs?mode=analyze");assert.equal(peekTrackedOpportunity(owner,"/internships",second.id),null);setAccount({...owner});assert.equal(peekTrackedOpportunity(owner,"/jobs",third.id),null);assert.equal(open(row,owner).ok,false);setAccount(null);
});
test("expiry fails closed and direct manual setup has no inferred role subtype",()=>{
 setAccount(owner);const first=open(),old=Date.now;try{Date.now=()=>old()+61000;assert.equal(peekTrackedOpportunity(owner,"/internships",first.id),null);}finally{Date.now=old;setAccount(null);}
 const form=trackedManualValues(normalizeTrackedOpportunity(row));assert.deepEqual(form,{title:row.role,company:row.company,location:row.location,workMode:"",description:row.requirements,applyLink:row.listingUrl,purpose:""});
});
test("existing mutation uses exact tracker identity and version, explicit nonblank authorized text only",()=>{
 const context=normalizeTrackedOpportunity(row),job={title:row.role,company:row.company,location:row.location,applyLink:row.listingUrl};assert.ok(trackedContextMatches(context,job));assert.equal(trackedContextMatches(context,{...job,company:"Other"}),false);assert.equal(trackedContextMatches(context,{...job,applyLink:"https://example.test/different"}),false);
 const text="Actual new user listing\nOne requirement";assert.deepEqual(requirementsAttachment(context,text),{path:"/api/applications/listing-fictional/requirements",payload:{requirements:text,expectedRevision:7}});assert.deepEqual(requirementsAttachment({id:"new-actual",revision:1},text),{path:"/api/applications/new-actual/requirements",payload:{requirements:text,expectedRevision:1}});for(const invalid of ["", " ","bad\u0000", "x".repeat(5001)])assert.equal(requirementsAttachment(context,invalid),null);assert.equal(requirementsAttachment({id:"new-actual"},text),null);assert.equal(trackerUserRequirements("\u202eunsafe"),null);
});
test("refinement reuses existing private volatile handoff, supports actual types and no saved PDF selection",()=>{
 setAccount(owner);for(const [opportunityType,type] of [["JOB","Other employment / freelance"],["INTERNSHIP","Industry internship"],["OTHER","Custom opportunity"],[null,"General review / Not sure"]]){let call;assert.equal(openTrackedRefinement((...args)=>call=args,{...row,opportunityType},owner),true);assert.equal(call[0],"/resume-refinement");const id=call[1].state.opportunityHandoffId;const context=peekOpportunityHandoff(owner,"refinement",id);assert.equal(context.type,type);assert.equal(context.text,row.requirements);assert.equal(context.company,row.company);assert.equal(Object.hasOwn(context,"recordId"),false);assert.equal(Object.hasOwn(context,"row"),false);assert.equal(takeOpportunityHandoff(owner,"refinement",id).text,row.requirements);}
 setAccount(null);
});

test("tracked analyzer result handoff preserves real broad type and only uses explicit opportunity purpose",()=>{
 assert.equal(trackedOpportunityPurpose("UNKNOWN"),"General review / Not sure");
 assert.equal(trackedOpportunityPurpose("OTHER"),"Custom opportunity");
 assert.equal(trackedOpportunityPurpose("JOB"),"Other employment / freelance");
 assert.equal(trackedOpportunityPurpose("INTERNSHIP"),"Industry internship");
 assert.equal(trackedOpportunityPurpose("OTHER","Research position"),"Research internship / fellowship");
 assert.equal(trackedOpportunityPurpose("JOB","Fresher job"),"Campus placement / graduate job");
 assert.equal(trackedOpportunityPurpose("JOB","Part-time job"),"Part-time role");
 assert.equal(trackedOpportunityPurpose("UNKNOWN","Apprenticeship"),"Professional development");
});
