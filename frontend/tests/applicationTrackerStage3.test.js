import test from 'node:test';
import assert from 'node:assert/strict';
import {compareOffers,suggestTrackerTasks,trackerMessageDraft,trackerEvents,trackerInsights,trackerMetrics,trackerCsv,trackerCalendar} from '../src/utils/applicationTracker.js';
const row=(id,status='APPLIED',fields={})=>({id,status,company:'Fictional Lab',role:'Software intern',...fields});
const offer=(amount='10000',currency='INR',period='MONTH',basis='STIPEND',extra={})=>({amount,currency,period,basis,status:'RECEIVED',...extra});
test('offer comparison keeps exact original values and only comparable units in a group',()=>{
 const x=compareOffers([row('a','OFFER',{offerDetails:offer('10000.50')}),row('b','OFFER',{offerDetails:offer('9000')}),row('c','OFFER',{offerDetails:offer('2000','USD')}),row('d','OFFER',{offerDetails:offer('10000','INR','YEAR')}),row('e','OFFER',{offerDetails:offer('10000','INR','MONTH','CTC')}),row('f','OFFER',{offer:{compensation:'Negotiable'}}),row('g','SAVED')]);
 assert.equal(x.offers.length,6);assert.equal(x.uncomparableCount,1);assert.equal(x.offers[0].details.amount,'10000.50');assert.deepEqual(x.groups.find(g=>g.key==='INR|MONTH|STIPEND').applicationIds,['a','b']);assert.equal(x.groups.length,4);assert.equal(x.offers.at(-1).legacyCompensation,'Negotiable');assert.equal(x.offers.at(-1).details.amount,null);
});
test('unknown or malformed amounts and basis do not compare',()=>{
 const rows=[row('a','OFFER',{offerDetails:offer('₹10000')}),row('b','OFFER',{offerDetails:offer('10000','INR','UNKNOWN')}),row('c','OFFER',{offerDetails:offer('10000','INR','MONTH','OTHER')})];assert.equal(compareOffers(rows).groups.length,0);
});
test('actual structured offer without explicit submission is recorded but not a conversion',()=>{
 const direct=row('a','SAVED',{offerDetails:offer()}),submitted=row('b','APPLIED',{offerDetails:offer('5000','INR','MONTH','STIPEND',{status:'ACCEPTED'})});
 assert.equal(trackerMetrics([direct,submitted]).offers,2);const x=trackerInsights([direct,submitted]);assert.equal(x.submitted,1);assert.equal(x.offers,1);assert.equal(x.accepted,1);
});
test('readiness suggestions conditional and deduplicated against completed tasks',()=>{
 const r=row('a','PREPARING',{opportunityType:'INTERNSHIP',requirements:'Actual documented skills',tasks:[{title:'Review opportunity requirements',completed:true}]});
 const suggestions=suggestTrackerTasks(r);assert.ok(suggestions.some(s=>s.key==='availability'));assert.ok(!suggestions.some(s=>s.key==='requirements'));assert.ok(!suggestions.some(s=>s.key==='job-conditions'));assert.deepEqual(suggestTrackerTasks({...r,archived:true}),[]);assert.deepEqual(suggestTrackerTasks({...r,status:'REJECTED'}),[]);
 const unknown=suggestTrackerTasks(row('b','SAVED'));assert.ok(unknown.some(s=>s.key==='clarify-type'));
});
test('typed open rounds create one practical optional action, not a completed assertion',()=>{
 const suggestions=suggestTrackerTasks(row('a','INTERVIEW',{rounds:[{type:'TECHNICAL_INTERVIEW',status:'SCHEDULED'},{type:'HR_INTERVIEW',status:'SCHEDULED'},{type:'ONLINE_ASSESSMENT',status:'COMPLETED'}]}));assert.equal(suggestions.filter(s=>s.key==='interview').length,1);assert.equal(suggestions.find(s=>s.key==='interview').path,'/interview-prep');assert.ok(!suggestions.some(s=>s.key==='assessment'));
});
test('only explicitly documented response flags count, completed round count separate',()=>{
 const rows=[row('a','APPLIED',{communications:[{date:'2026-12-20',subject:'Followup'}]}),row('b','APPLIED',{communications:[{date:'2026-12-20',responseRecorded:true}]}),row('c','APPLIED',{rounds:[{type:'HR_INTERVIEW',status:'SCHEDULED'}]}),row('d','APPLIED',{rounds:[{type:'HR_INTERVIEW',status:'COMPLETED'},{type:'TECHNICAL_INTERVIEW',status:'PASSED'}]}),row('e','APPLIED',{communications:[{date:'invalid',responseRecorded:true}]}),row('f','APPLIED',{rounds:[{type:'ONLINE_ASSESSMENT',status:'PASSED'}]})];
 const x=trackerInsights(rows);assert.equal(x.submitted,6);assert.equal(x.responses,3);assert.equal(x.interviews,2);assert.equal(x.interviewsCompleted,1);assert.equal(x.assessmentsCompleted,1);
});
test('follow-up events use actual entered dates and generic title; no private communications export',()=>{
 const r=row('a','APPLIED',{communications:[{id:'c1',followUpDate:'2027-01-02',followUpDone:false,subject:'PRIVATE_SUBJECT',summary:'PRIVATE_SUMMARY',contactId:'PRIVATE_CONTACT'},{id:'c2',followUpDate:'2027-01-03',followUpDone:true},{id:'c3',followUpDate:'invalid'}],contacts:[{email:'private@example.test',notes:'PRIVATE_CONTACT_NOTE'}],roundReflections:[{feedback:'PRIVATE_FEEDBACK'}]});
 const list=trackerEvents([r,{...r,id:'b',archived:true},{...r,id:'c',status:'CLOSED'}]);assert.deepEqual(list.map(e=>[e.date,e.kind,e.title]),[['2027-01-02','communication','Communication follow-up']]);for(const output of [trackerCsv([r]),trackerCalendar([r],new Date('2026-12-27T00:00:00Z'))])for(const privateText of ['PRIVATE_SUBJECT','PRIVATE_SUMMARY','PRIVATE_CONTACT','PRIVATE_CONTACT_NOTE','PRIVATE_FEEDBACK','private@example.test'])assert.ok(!output.includes(privateText));
});
test('drafts are editable text with factual record title and placeholders only',()=>{
 const r=row('a','APPLIED',{contacts:[{name:'PRIVATE_NAME',email:'private@example.test'}],communications:[{summary:'PRIVATE_SUMMARY'}]});for(const kind of ['FOLLOW_UP','THANK_YOU','CLARIFICATION','OFFER_QUESTIONS','ACCEPTANCE','DECLINE','WITHDRAWAL']){const d=trackerMessageDraft(r,kind);assert.ok(d.body.includes(r.role)&&d.body.includes(r.company)&&d.body.includes('[recipient name]')&&d.body.includes('[your name]'));assert.ok(!d.body.includes('PRIVATE')&&!d.body.includes('private@example.test'));}assert.equal(trackerMessageDraft(r,'INVALID'),null);assert.ok(trackerMessageDraft({},'CLARIFICATION').body.includes('[opportunity title]'));
});
