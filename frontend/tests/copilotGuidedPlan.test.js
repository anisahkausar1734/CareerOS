import test from 'node:test';
import assert from 'node:assert/strict';
import {COPILOT_PRIORITIES,copilotCareerContext,copilotPriorityChoices,copilotPlanSignature,buildCopilotPlan} from '../src/utils/copilotGuidedPlan.js';
const student={fullName:'Fictional Student',currentYear:'3rd Year',branch:'CSE',dreamRole:'Backend Developer',exploring:false,nextGoal:'FIND_INTERNSHIP',weeklyHours:1,skills:['Java','SQL'],graduationYear:2028};
const evidence={projects:[],applications:[],resume:{status:'RESUME_REQUIRED'},skillGap:{analysisStatus:'READY',saved:true,targetRole:'Backend Developer',prioritySkills:['REST APIs']},roadmap:{status:'READY',targetRole:'Backend Developer',completedCount:1,milestones:[{},{}]}};
test('compact context keeps unknown distinct from actual zero and no stale resume flag',()=>{
 let c=copilotCareerContext({...student,hasResume:true},{});assert.equal(c.projects,null);assert.equal(c.applications,null);assert.equal(c.resume,'UNAVAILABLE');assert.equal(c.roadmap,null);
 c=copilotCareerContext(student,evidence);assert.equal(c.projects,0);assert.equal(c.applications,0);assert.equal(c.resume,'NOT_RECORDED');assert.deepEqual(c.skills,['Java','SQL']);
 assert.equal(copilotCareerContext({...student,exploring:true},evidence).role,null);assert.equal(copilotCareerContext({...student,exploring:null},evidence).role,'Backend Developer');
});
test('recommended four to six distinct options by stage and actual goal/record',()=>{
 assert.equal(new Set(COPILOT_PRIORITIES.map(p=>p.id)).size,COPILOT_PRIORITIES.length);
 for(const currentYear of ['1st Year','2nd Year','3rd Year','4th Year','Unknown']){
  const {recommended,all}=copilotPriorityChoices({...student,currentYear},evidence);assert.ok(recommended.length>=4&&recommended.length<=6);assert.equal(new Set(recommended.map(p=>p.id)).size,recommended.length);assert.ok(all.length>=20);
 }
 assert.equal(copilotPriorityChoices({...student,exploring:true},{}).recommended[0].id,'explore');
 assert.equal(copilotPriorityChoices(student,evidence).recommended[0].id,'internships');
});
test('explicit Resume task uses working builder and exact persistence DTO without identity/signature',()=>{
 const r=buildCopilotPlan(student,evidence,{priority:'resume'});assert.equal(r.nextAction.path,'/resume-center?view=builder');assert.equal(r.nextAction.priority,'START_NOW');assert.equal(r.plan.priority,'resume');assert.equal(r.plan.tasks.length,r.tasks.length);assert.ok(r.plan.tasks.every(t=>t.dueDate===null&&t.status==='TODO'));
 assert.ok(!JSON.stringify(r.plan).includes('Fictional Student'));assert.ok(!Object.hasOwn(r.plan,'signature'));assert.deepEqual(Object.keys(r.plan),['priority','title','summary','reason','strengths','improvements','tasks']);
});
test('time budget exact bounds, no invented schedule, no pressure at zero',()=>{
 const r=buildCopilotPlan(student,evidence,{priority:'projects',minutes:20});assert.ok(r.tasks.reduce((n,t)=>n+t.minutes,0)<=20);assert.equal(r.weeklyMinutes,20);
 const none=buildCopilotPlan({...student,weeklyHours:null},evidence);assert.equal(none.weeklyMinutes,null);assert.ok(none.tasks.every(t=>t.minutes===null));assert.equal(buildCopilotPlan({...student,weeklyHours:0},evidence).tasks.length,0);assert.equal(buildCopilotPlan(student,evidence,{minutes:0}).status,'PAUSED');
});
test('unknown profile permits general suggestion, not fabricated counts or deadline',()=>{
 const r=buildCopilotPlan(null,{}, {priority:'projects'});assert.equal(r.status,'PROFILE_UNAVAILABLE');assert.equal(r.nextAction.path,'/projects');assert.equal(r.nextAction.minutes,null);assert.match(r.nextAction.reason,/General suggestion/);
 const unknown=buildCopilotPlan(student,{}, {priority:'projects'});assert.ok(unknown.improvements.some(a=>a.includes('unavailable')));assert.ok(!unknown.improvements.some(a=>a.includes('No projects are recorded')));
});
test('relevant evidence alters local signature; order, theme or name do not',()=>{
 const sig=copilotPlanSignature(student,evidence,{priority:'resume'});assert.equal(sig,copilotPlanSignature({...student,fullName:'Different',theme:'dark',skills:['SQL','Java']},evidence,{priority:'resume'}));assert.notEqual(sig,copilotPlanSignature({...student,weeklyHours:2},evidence,{priority:'resume'}));assert.notEqual(sig,copilotPlanSignature(student,{...evidence,projects:[{status:'COMPLETED'}]},{priority:'resume'}));assert.notEqual(sig,copilotPlanSignature(student,evidence,{priority:'projects'}));
});
test('hosted refuses live search/GitHub actions, actual unsupported branch neutral',()=>{
 const hosted=buildCopilotPlan(student,evidence,{priority:'internships',hosted:true});assert.ok(!hosted.tasks.some(t=>['/jobs','/internships','/project-intelligence'].includes(t.path)));
 const r=buildCopilotPlan({...student,branch:'Mechanical',dreamRole:'Mechanical Engineer'}, {...evidence,skillGap:{analysisStatus:'UNSUPPORTED_ROLE'},roadmap:{status:'UNSUPPORTED_ROLE'}},{priority:'skills'});assert.equal(r.nextAction.path,'/career-explorer');
});
