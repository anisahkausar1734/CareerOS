import test from 'node:test';
import assert from 'node:assert/strict';
import {progressDateRange,progressEventDate,progressTimeline,progressReport,progressTrend,compareProgressObservations} from '../src/utils/progressAnalytics.js';
const state=values=>Object.fromEntries(Object.entries(values).map(([k,value])=>[k,{available:true,value}]));
const profile={currentYear:'3rd Year',dreamRole:'Backend Developer',exploring:false,branch:'CSE',nextGoal:'FIND_INTERNSHIP',skills:['Java','SQL','java']};
const fixture=state({profile,skill:{analysisStatus:'READY',targetRole:'Backend Developer',matchedSkills:['Java'],missingSkills:['REST APIs']},roadmap:{status:'READY',targetRole:'Backend Developer',milestones:[{completed:true},{completed:false}]},projects:[{id:'p1',projectName:'Fictional',status:'COMPLETED',createdAt:'2026-12-20T09:00',updatedAt:'2026-12-24T12:00',publicEvidence:{fetchedAt:'2026-12-23T20:00:00Z'}},{id:'p1',status:'COMPLETED'}],resume:{status:'READY',uploadedAt:'2026-12-21T09:00',documentEvidence:{hasPdf:true}},resumePortfolio:[{recordId:'r1',uploadedAt:'2026-12-22T09:00'}],interviews:[{id:'i1',status:'COMPLETED',mode:'SIMULATION',completedAt:'2026-12-25T20:00:00Z',bankVersion:'interview-practice-v1',context:{role:'Backend Developer',level:'Beginner'},summary:{total:3,objectiveAnswered:2,objectiveCorrect:1,writtenAnswered:1,selfReviewed:1}},{id:'i2',status:'IN_PROGRESS',mode:'SIMULATION',summary:{objectiveAnswered:1,objectiveCorrect:null}}],applications:[{id:'a',role:'Fictional internship',opportunityType:'INTERNSHIP',status:'OFFER',savedDate:'2026-12-19',applicationDate:'2026-12-20',statusHistory:[{from:'SAVED',to:'APPLIED',at:'2026-12-20T01:00:00Z'},{from:'APPLIED',to:'OFFER',at:'2026-12-26T03:00:00Z'}]},{id:'b',status:'OFFER',savedDate:'2026-12-20'}],plans:[{id:'plan',createdAt:'2026-12-21T08:00:00Z',updatedAt:'2026-12-26T12:00:00Z',plan:{tasks:[{id:'t',status:'COMPLETED'}]}}]});
test('date-only and India timestamp interpretation, period inclusive, explicit custom only',()=>{
 assert.equal(progressEventDate('2026-12-27T20:00:00Z'),'2026-12-28');assert.equal(progressEventDate('2026-12-27T20:00'),'2026-12-27');assert.equal(progressEventDate('2026-02-30T09:00'),null);
 assert.deepEqual(progressDateRange({period:'7',today:'2027-01-01'}),{label:'Last 7 days',start:'2026-12-26',end:'2027-01-01',valid:true});assert.equal(progressDateRange({period:'CUSTOM',start:'2027-01-02',end:'2027-01-01',today:'2027-01-02'}).valid,false);assert.equal(progressDateRange({period:'SEMESTER',today:'2027-01-01'}).valid,false);
});
test('six current cards use actual known counts; unknown does not become zero',()=>{
 const r=progressReport(fixture,{today:'2026-12-27'});assert.deepEqual(r.metrics.map(m=>m.value),[1,2,1,2,1,1]);assert.equal(r.breakdowns.applications.explicitApplied,1);assert.equal(r.breakdowns.goals.completed,1);
 assert.ok(progressReport({}).metrics.every(m=>m.value===null));assert.equal(progressReport(state({projects:[],interviews:[],applications:[]})).metrics.find(m=>m.id==='projects').value,0);
});
test('timeline never invents completion date from updatedAt or duplicates saved status submission',()=>{
 const events=progressTimeline(fixture);assert.equal(events.filter(e=>e.title==='Project added').length,1);assert.ok(!events.some(e=>e.title==='Project completed'||e.title==='Project added'&&e.date==='2026-12-24'));assert.equal(events.filter(e=>e.title==='Application date recorded').length,1);assert.ok(!events.some(e=>e.title==='Marked applied'));assert.equal(events.find(e=>e.title==='Public repository evidence reviewed').date,'2026-12-24');assert.equal(events.filter(e=>e.category==='interviews').length,1);assert.equal(events.filter(e=>e.category==='goals').length,1);
});
test('filter timeline/trend only actual dates and category; current snapshot untouched',()=>{
 const r=progressReport(fixture,{period:'CUSTOM',start:'2026-12-25',end:'2026-12-27',today:'2026-12-27',category:'applications'});assert.equal(r.timeline.length,1);assert.equal(r.timeline[0].title,'Offer status recorded');assert.deepEqual(r.trend,[{date:'2026-12-26',count:1}]);assert.deepEqual(r.metrics.map(m=>m.value),[1,2,1,2,1,1]);assert.deepEqual(progressTrend([],{valid:true,start:'2026-01-01',end:'2026-12-31'}),[]);
});
test('alternate role does not fake same-role readiness or decline; alias current matches',()=>{
 const r=progressReport(fixture,{role:'Frontend Developer'});assert.equal(r.context.roleComparable,false);assert.equal(r.metrics[0].value,null);assert.equal(r.breakdowns.skills.matched,null);assert.equal(r.metrics[1].value,2);
 const a=progressReport({...fixture,profile:{available:true,value:{...profile,dreamRole:'Backend Engineer'}}},{role:'Backend Developer'});assert.equal(a.context.roleComparable,true);assert.equal(a.metrics[0].value,1);
});
test('snapshot comparison same version/context and exact roadmap identity only',()=>{
 const a={observedAt:'2026-12-27T12:00:00Z',definitionVersion:'career-progress-v1',comparisonKey:'same',roadmapKey:'plan',metrics:{recordedSkills:4,roadmapChecked:2}},b={...a,observedAt:'2026-12-20T12:00:00Z',metrics:{recordedSkills:2,roadmapChecked:1}};
 assert.equal(compareProgressObservations(a,b,'recordedSkills').change,2);assert.equal(compareProgressObservations(a,{...b,comparisonKey:'other'},'recordedSkills'),null);assert.equal(compareProgressObservations(a,{...b,roadmapKey:'other'},'roadmapChecked'),null);assert.equal(compareProgressObservations(a,{...b,metrics:{recordedSkills:null}},'recordedSkills'),null);assert.equal(compareProgressObservations(a,a,'recordedSkills'),null);
});
test('authored objective and written self-review are distinct per completed session',()=>{
 const r=progressReport(fixture);const sessions=r.breakdowns.interviews.observedSessions;assert.equal(sessions.length,1);assert.equal(sessions[0].objectiveCorrect,1);assert.equal(sessions[0].writtenSelfReviewed,1);assert.equal(sessions[0].level,'Beginner');assert.equal(r.breakdowns.applications.insights.submitted,1);
});

test('purpose orders relevant dimensions and actions without changing recorded metrics',()=>{
 const research=progressReport(fixture,{purpose:'RESEARCH_INTERNSHIP'}),job=progressReport(fixture,{purpose:'GRADUATE_JOB'});assert.equal(research.dimensions[0].id,'learning');assert.equal(job.dimensions[0].id,'applications');assert.deepEqual(research.metrics.map(m=>m.value),job.metrics.map(m=>m.value));assert.equal(research.actions[0].path,'/roadmap');
});
