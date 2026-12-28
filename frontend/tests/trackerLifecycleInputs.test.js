import test from "node:test";
import assert from "node:assert/strict";
import {emptyLifecycle,emptyOpportunity,emptyOfferDetails,lifecycleValidation,lifecyclePayload} from "../src/utils/trackerLifecycleInputs.js";
const today="2026-12-27";
const form=()=>({...emptyLifecycle(),rounds:[{id:"round-a",title:"Interview"}]});
const contact={id:"contact-a",name:"Fictional Contact",email:"fictional@example.test",profileUrl:"https://example.test/profile",role:"Hiring coordinator"};
const communication={id:"comm-a",date:"2026-12-26",channel:"Email",subject:"Application acknowledgment",contactId:"contact-a",followUpDate:"2026-12-30",followUpDone:false,responseRecorded:true};
test("local only changed nested fields, hosted omits all even if supplied",()=>{
 const value={...form(),contacts:[contact]};
 assert.deepEqual(lifecyclePayload(value,null,true),{});
 assert.deepEqual(lifecyclePayload(value,null,false),{contacts:[contact]});
 assert.deepEqual(lifecyclePayload(value,{contacts:[contact]},false),{});
 assert.deepEqual(lifecyclePayload(form(),{contacts:[contact]},false),{contacts:[]});
});
test("valid optional actual lifecycle and scheduled future dates accepted",()=>{
 const value={...form(),contacts:[contact],communications:[communication],opportunityDetails:{...emptyOpportunity(),category:"Research internship",startDate:"2027-05-01",endDate:"2027-07-01",weeklyHours:20},roundReflections:[{id:"reflection-a",roundId:"round-a",recordedDate:today,feedbackSource:"STUDENT",topics:"Methods"}],offerDetails:{...emptyOfferDetails(),amount:"12000.50",currency:"INR",basis:"STIPEND",period:"MONTH",status:"RECEIVED",receivedDate:today}};
 assert.equal(Object.values(lifecycleValidation(value,today)).filter(Boolean).length,0);
});
test("invalid records and dependent removal are flagged; no silent correction",()=>{
 const value={...form(),contacts:[{...contact,email:"not-email"}],communications:[{...communication,contactId:"missing"}],roundReflections:[{id:"reflection-a",roundId:"deleted-round",recordedDate:today}]};
 const errors=lifecycleValidation(value,today);
 assert.ok(errors["contact.contact-a"]);assert.match(errors["communication.comm-a"],/retained contact/);assert.match(errors["reflection.reflection-a"],/retained round/);
 assert.equal(value.communications[0].contactId,"missing");
});
test("past actual dates, schedule ordering, compensation and hours validation",()=>{
 const value={...form(),communications:[{...communication,contactId:null,date:"2027-01-01"}],roundReflections:[{id:"reflection-a",roundId:"round-a",recordedDate:"2027-01-01"}],opportunityDetails:{...emptyOpportunity(),startDate:"2027-05-01",endDate:"2027-04-01",weeklyHours:169},offerDetails:{...emptyOfferDetails(),amount:"₹10000",currency:"IN",period:"YRS",receivedDate:"2027-02-01"}};
 const e=lifecycleValidation(value,today);
 for(const k of ["communication.comm-a","reflection.reflection-a","opportunity.endDate","opportunity.weeklyHours","offer.amount","offer.currency","offer.period","offer.receivedDate"])assert.ok(e[k],k);
 assert.ok(lifecycleValidation({...form(),communications:[{...communication,contactId:null,followUpDate:null,followUpDone:true}]},today)["communication.comm-a"]);
});
