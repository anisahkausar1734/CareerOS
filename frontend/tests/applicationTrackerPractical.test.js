import test from 'node:test';
import assert from 'node:assert/strict';
import {filterApplications,trackerReminderEvents,trackerWeekDays,trackerWeeklyGoal,trackerRequirementFrequency,trackerCalendar,trackerCsv} from '../src/utils/applicationTracker.js';
const row=(id,fields={})=>({id,status:'PREPARING',company:'Fictional Lab',role:'Intern',...fields});
test('case-insensitive exact tags, multiple all-match, search and pinned filters',()=>{
 const rows=[row('a',{tags:['Research','Python'],pinned:true,updatedDate:'2026-12-20'}),row('b',{tags:['research lab','python'],updatedDate:'2026-12-27'}),row('c',{tags:['RESEARCH'],updatedDate:'2026-12-26'})];
 assert.deepEqual(filterApplications(rows,{tags:['research','PYTHON']}).map(x=>x.id),['a']);assert.deepEqual(filterApplications(rows,{tags:['research']}).map(x=>x.id),['a','c']);assert.deepEqual(filterApplications(rows,{search:'research lab'}).map(x=>x.id),['b']);assert.deepEqual(filterApplications(rows,{pinned:'pinned'}).map(x=>x.id),['a']);assert.deepEqual(filterApplications(rows,{pinned:'unpinned'}).map(x=>x.id),['b','c']);
});
test('default or explicit pinned sort stable while explicit deadline/company not changed',()=>{
 const rows=[row('a',{pinned:true,updatedDate:'2026-12-20',deadline:'2027-01-02',company:'Z'}),row('b',{updatedDate:'2026-12-27',deadline:'2026-12-30',company:'A'}),row('c',{updatedDate:'2026-12-27',company:'B'})];
 for(const sort of ['updated','pinned'])assert.deepEqual(filterApplications(rows,{sort}).map(x=>x.id),['a','b','c']);assert.deepEqual(filterApplications(rows,{sort:'deadline'}).map(x=>x.id),['b','a','c']);assert.deepEqual(filterApplications(rows,{sort:'company'}).map(x=>x.id),['b','c','a']);
});
test('reminder windows bounded, zero due day, null no pretend reminder, actual dates unchanged',()=>{
 const rows=[row('a',{deadline:'2027-01-02',reminderLeadDays:7}),row('b',{deadline:'2026-12-27',reminderLeadDays:0}),row('c',{deadline:'2026-12-28',reminderLeadDays:0}),row('d',{deadline:'2026-12-28',reminderLeadDays:null}),row('e',{deadline:'2026-12-28',reminderLeadDays:31}),row('f',{deadline:'2026-12-28',reminderLeadDays:-1}),row('g',{deadline:'2026-12-28',reminderLeadDays:2.5}),row('h',{deadline:'2026-12-28',reminderLeadDays:'7'}),row('i',{deadline:'2026-12-25',reminderLeadDays:0}),row('j',{deadline:'2026-12-27',reminderLeadDays:0,archived:true})];
 const events=trackerReminderEvents(rows,'2026-12-27'),e=id=>events.find(x=>x.applicationId===id);
 assert.equal(e('a').date,'2027-01-02');assert.equal(e('a').reminderDate,'2026-12-26');assert.equal(e('a').reminderEligible,true);assert.equal(e('b').reminderEligible,true);assert.equal(e('c').reminderEligible,false);assert.equal(e('i').urgency,'overdue');assert.equal(e('i').reminderEligible,true);for(const id of ['d','e','f','g','h']){assert.equal(e(id).reminderLeadDays,null);assert.equal(e(id).reminderDate,null);assert.equal(e(id).reminderEligible,false);}assert.equal(e('j'),undefined);
 const cal=trackerCalendar([rows[0]],new Date('2026-12-27T00:00:00Z'));assert.ok(cal.includes('DTSTART;VALUE=DATE:20270102'));assert.ok(!cal.includes('DTSTART;VALUE=DATE:20261226'));
});
test('week crosses year and leap day without timezone rollovers',()=>{
 assert.deepEqual(trackerWeekDays('2027-01-01'),['2026-12-28','2026-12-29','2026-12-30','2026-12-31','2027-01-01','2027-01-02','2027-01-03']);assert.equal(trackerWeekDays('2028-02-29')[1],'2028-02-29');assert.equal(trackerWeekDays('2026-12-27')[0],'2026-12-21');
});
test('weekly goal counts unique explicitly dated submissions only through today, optional not a pressure metric',()=>{
 const rows=[row('a',{status:'APPLIED',applicationDate:'2026-12-28'}),row('b',{status:'OFFER',applicationDate:'2027-01-01',archived:true}),row('c',{status:'APPLIED'}),row('d',{status:'APPLIED',applicationDate:'2027-01-02'}),row('e',{applicationDate:'2027-02-30'}),row('f',{applicationDate:'2026-12-27'}),row('a',{applicationDate:'2026-12-29'})];
 assert.deepEqual(trackerWeeklyGoal(rows,3,'2027-01-01'),{weekStart:'2026-12-28',weekEnd:'2027-01-03',submitted:2,goal:3,remaining:1});assert.equal(trackerWeeklyGoal(rows,1,'2027-01-01').remaining,0);for(const goal of [0,-1,2.5,101,'3',null])assert.equal(trackerWeeklyGoal(rows,goal,'2027-01-01').goal,null);
});
test('frequency uses reviewed explicit saved requirement text and unique opportunity count, not profile or notes',()=>{
 const rows=[row('a',{requirements:'Required skills:\n- Java\n- SQL\nPreferred skills:\n- Python\n- React not required',notes:'PRIVATE_NOTES'}),row('b',{requirements:'Must have SQL\nRequired skills:\n- Java or Python'}),row('c',{requirements:'PRIVATE_UNRECOGNIZED'}),row('d',{notes:'Required skills: Kotlin',providerDescription:'Required skills: Kotlin'}),row('a',{requirements:'Required skills:\n- Kotlin'})],x=trackerRequirementFrequency(rows);
 assert.equal(x.opportunities,3);assert.equal(x.assessedOpportunities,2);assert.deepEqual(x.terms.find(t=>t.label==='SQL'),{label:'SQL',count:2,mandatoryCount:2});assert.deepEqual(x.terms.find(t=>t.label==='Python'),{label:'Python',count:2,mandatoryCount:0});assert.ok(!x.terms.some(t=>['React','Kotlin'].includes(t.label)));assert.ok(!JSON.stringify(x).includes('PRIVATE'));assert.ok(!trackerCsv(rows).includes('PRIVATE'));
});
