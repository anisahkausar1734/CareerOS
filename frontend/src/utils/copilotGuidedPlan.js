import {yearAwarePlan} from './yearAwarePlan.js';
import {nextGoalLabel} from './nextGoals.js';

const clean=v=>typeof v==='string'?v.trim():'';
const bounded=(v,max)=>clean(v).slice(0,max);
const arr=v=>Array.isArray(v)?v:[];
const knownYears=['1st Year','2nd Year','3rd Year','4th Year'];
const safeSkills=v=>[...new Map(arr(v).filter(x=>typeof x==='string'&&x.trim()&&x.length<=80).map(x=>[x.trim().toLowerCase(),x.trim()])).values()].slice(0,80);
const choices=[
 ['explore','Explore career options','Try reviewed pathways and small exercises.','compare'],
 ['interests','Identify my technical interests','Compare real topics without choosing a final role.','compare'],
 ['skills','Improve my technical skills','Start with reviewed skills and practical work.','gap'],
 ['skill_gaps','Understand my skill gaps','Find role-rubric gaps, not a hiring score.','gap'],
 ['learning','Learn a new technology','Choose a manageable learning topic.','learn'],
 ['problem_solving','Improve problem-solving','Practice a small problem and explain your reasoning.','learn'],
 ['projects','Build better projects','Develop or document a small project.','project'],
 ['portfolio','Strengthen my portfolio','Record actual work, tests and limitations.','project'],
 ['github','Improve my GitHub profile','Review public repository evidence if available.','project'],
 ['resume','Improve my Resume','Review a document or create a truthful draft.','resume'],
 ['tailor','Tailor my Resume','Align actual evidence with supplied requirements.','resume'],
 ['internships','Find an internship','Explore or track an actual opportunity.','opportunity'],
 ['placements','Prepare for placements','Organize preparation and applications.','prep'],
 ['graduate_jobs','Prepare for graduate jobs','Review requirements and track opportunities.','opportunity'],
 ['off_campus','Explore off-campus opportunities','Compare verified listing details yourself.','opportunity'],
 ['applications','Improve my application strategy','Review recorded status and next steps.','opportunity'],
 ['opportunity','Prepare for a specific opportunity','Compare supplied requirements and evidence.','opportunity'],
 ['interviews','Prepare for interviews','Practice an authored question and reflect.','prep'],
 ['communication','Improve communication skills','Explain your own work aloud and review.','prep'],
 ['research','Explore research opportunities','Clarify a research question and methods.','study'],
 ['higher_studies','Prepare for higher studies','Clarify subjects and check actual requirements.','study'],
 ['semester','Plan my semester','Choose achievable learning priorities.','roadmap'],
 ['weekly','Manage my preparation time','Build a small flexible plan using your time.','roadmap'],
 ['next','Understand my next step','Use the available profile and current records.','saved'],
 ['setback','Reflect on an unsuccessful application','Review documented evidence without guessing why.','opportunity']
].map(([id,label,description,priority])=>Object.freeze({id,label,description,priority}));
export const COPILOT_PRIORITIES=Object.freeze(choices);
const byId=new Map(choices.map(c=>[c.id,c]));
const goalChoices={EXPLORE_CAREERS:['explore','interests','projects'],LEARN_SKILLS:['skills','skill_gaps','learning'],BUILD_PROJECTS:['projects','portfolio','github'],FIND_INTERNSHIP:['internships','resume','projects'],PREPARE_PLACEMENTS:['placements','interviews','resume'],HIGHER_STUDIES:['higher_studies','research','projects'],NOT_SURE:['next','explore','weekly']};
const stageChoices={'1st Year':['explore','interests','skills','projects'],'2nd Year':['skills','projects','portfolio','semester'],'3rd Year':['internships','resume','projects','interviews'],'4th Year':['placements','graduate_jobs','interviews','applications']};
const recordedCount=v=>Array.isArray(v)?v.length:null;
const actualResume=evidence=>{
 const status=evidence?.resume?.status;
 if(status==='READY')return 'AVAILABLE';
 if(status==='RESUME_REQUIRED')return 'NOT_RECORDED';
 if(status==='TEXT_UNAVAILABLE')return 'TEXT_UNAVAILABLE';
 return 'UNAVAILABLE';
};
const actualRoadmap=evidence=>{
 const r=evidence?.roadmap;
 if(r?.status!=='READY'||!Array.isArray(r.milestones)||!Number.isInteger(r.completedCount)||r.completedCount<0||r.completedCount>r.milestones.length)return null;
 return {completed:r.completedCount,total:r.milestones.length,target:bounded(r.targetRole,100)};
};
export function copilotCareerContext(profile,evidence={}){
 const role=profile&&!profile.exploring?bounded(profile.dreamRole,100):'';
 return {available:!!profile,name:bounded(profile?.fullName,100)||null,role:role||null,exploring:profile?.exploring===true||!role,branch:bounded(profile?.branch,100)||null,year:knownYears.includes(profile?.currentYear)?profile.currentYear:null,
  graduationYear:Number.isInteger(profile?.graduationYear)?profile.graduationYear:null,goal:nextGoalLabel(profile?.nextGoal),goalId:clean(profile?.nextGoal)||null,
  weeklyHours:Number.isInteger(profile?.weeklyHours)&&profile.weeklyHours>=0&&profile.weeklyHours<=40?profile.weeklyHours:null,
  skills:safeSkills(profile?.skills),projects:recordedCount(evidence.projects),applications:recordedCount(evidence.applications),resume:actualResume(evidence),roadmap:actualRoadmap(evidence),
  skillGap:typeof evidence.skillGap?.analysisStatus==='string'?evidence.skillGap.analysisStatus:null};
}
export function copilotPriorityChoices(profile,evidence={}){
 const c=copilotCareerContext(profile,evidence),ids=[];
 const add=(...values)=>{for(const id of values)if(byId.has(id)&&!ids.includes(id))ids.push(id)};
 if(c.exploring)add('explore','interests');
 add(...(goalChoices[c.goalId]||[]));
 if(Array.isArray(evidence.applications)&&evidence.applications.some(r=>r&&!r.archived&&['INTERVIEW','INTERVIEW_IN_PROGRESS'].includes(r.status)))add('interviews');
 if(c.resume==='NOT_RECORDED'&&['3rd Year','4th Year'].includes(c.year))add('resume');
 if(c.projects===0)add('projects');
 add(...(stageChoices[c.year]||['next','weekly','skills']));
 add('next','weekly','projects','resume','interviews');
 return {recommended:ids.slice(0,6).map(id=>byId.get(id)),all:COPILOT_PRIORITIES};
}
const pathByPriority={learning:'/resources',problem_solving:'/resources',github:'/project-intelligence',tailor:'/resume-refinement',opportunity:'/internships?mode=analyze',applications:'/application-tracker',setback:'/application-tracker',off_campus:'/jobs',graduate_jobs:'/jobs',internships:'/internships',communication:'/interview-prep',research:'/profile/edit',higher_studies:'/profile/edit'};
const effort={compare:25,profile:10,gap:20,roadmap:35,learn:30,project:40,resume:25,prep:25,opportunity:25,study:20};
function taskFrom(action,c,hosted){
 let title=action.title,reason=action.reason,path=action.path;
 if(action.id==='resume'){
  if(hosted){title='Draft a fictional Resume';reason='Use the closed pilot with fictional content only.';path='/resume-center?view=builder'}
  else if(c.resume==='NOT_RECORDED'){title='Create a first Resume draft';reason='Record actual learning and work honestly; a PDF upload is optional.';path='/resume-center?view=builder'}
  else{title=c.resume==='AVAILABLE'?'Review your Resume':'Check your Resume options';reason=c.resume==='AVAILABLE'?'Review current document evidence and choose one truthful improvement.':'Document status is incomplete or unavailable; do not assume a document is missing.';path='/resume-center'}
 }
 if(action.id==='project'&&c.projects===null){title='Review your portfolio options';reason='Project records could not be confirmed; choose a real existing project or a small practice idea.'}
 if(action.id==='opportunity'&&c.applications===null){title='Review opportunity options';reason='Application records are unavailable, so no existing application or outcome is assumed.'}
 return {id:action.id,title,reason,path,minutes:effort[action.id]??20,priority:'NEXT',status:'TODO',outcome:'Complete one small, truthful action and record what you learned.',dueDate:null};
}
const statusText=v=>typeof v==='string'?v:null;
export function copilotPlanSignature(profile,evidence={},options={}){
 const c=copilotCareerContext(profile,evidence),g=evidence.skillGap;
 // Local staleness identity only. No owner ID, raw private document,
 // arbitrary text, credentials, theme or unrelated profile fields.
 return JSON.stringify({version:1,year:c.year,role:c.role,exploring:c.exploring,branch:c.branch,graduationYear:c.graduationYear,goal:c.goalId,hours:c.weeklyHours,
  skills:c.skills.map(x=>x.toLowerCase()).sort(),projectCount:c.projects,projectStages:Array.isArray(evidence.projects)?evidence.projects.map(p=>statusText(p?.status)||'UNKNOWN').sort():null,
  resume:c.resume,roadmap:c.roadmap,applicationCount:c.applications,applicationStages:Array.isArray(evidence.applications)?evidence.applications.map(a=>[statusText(a?.status)||'UNKNOWN',a?.archived===true]).sort((a,b)=>JSON.stringify(a).localeCompare(JSON.stringify(b))):null,
  skillGap:c.skillGap,skillGapSaved:g?.saved===true,priority:byId.has(options.priority)?options.priority:'next',minutes:Number.isInteger(options.minutes)?options.minutes:null});
}
export function buildCopilotPlan(profile,evidence={},options={}){
 const c=copilotCareerContext(profile,evidence),priority=byId.get(options.priority)||byId.get('next'),hosted=options.hosted===true;
 const signature=copilotPlanSignature(profile,evidence,{priority:priority.id,minutes:options.minutes});
 const base={priority:priority.id,priorityLabel:priority.label,profileContext:c,strengths:[],improvements:[],tasks:[],weeklyMinutes:null,nextAction:null,signature};
 if(!profile){
  const path=pathByPriority[priority.id]||({compare:'/career-explorer',gap:'/skill-gap',project:'/projects',resume:'/resume-center?view=builder',prep:'/interview-prep',opportunity:'/application-tracker',study:'/profile/edit',learn:'/resources',roadmap:'/roadmap?view=explore',saved:'/roadmap?view=explore'})[priority.priority]||'/dashboard';
  const safePath=hosted&&['/jobs','/internships','/internships?mode=analyze','/project-intelligence'].includes(path)?'/application-tracker':path;
  const tasks=[{id:'chosen-'+priority.id,title:priority.label,reason:'General suggestion; profile details could not be confirmed.',path:safePath,minutes:null,priority:'START_NOW',status:'TODO',outcome:'Choose one small activity that fits your actual circumstances.',dueDate:null}];
  return finish({...base,status:'PROFILE_UNAVAILABLE',improvements:['Profile details are unavailable. General guidance remains available.'],tasks,nextAction:tasks[0]},priority);
 }
 const requested=priority.priority==='saved'?undefined:priority.priority,plan=yearAwarePlan(profile,evidence,{hosted,priority:requested});
 const strengths=[],improvements=[];
 if(c.skills.length)strengths.push(c.skills.length+' practiced skill label'+(c.skills.length===1?'':'s')+' recorded by you; not independently verified.');
 else improvements.push('No practiced skill labels are recorded yet; this does not establish that you lack skills.');
 if(c.projects!==null){if(c.projects>0)strengths.push(c.projects+' private project record'+(c.projects===1?'':'s')+'.');else improvements.push('No projects are recorded; add work only when you have something genuine to document.')}
 else improvements.push('Project records are unavailable; no project gap is inferred.');
 if(c.resume==='AVAILABLE')strengths.push('A saved Resume has readable review evidence.');else if(c.resume==='NOT_RECORDED')improvements.push('A Resume is not recorded; drafting one is optional.');else improvements.push('Resume evidence is unavailable or text cannot be reviewed.');
 if(c.roadmap)strengths.push(c.roadmap.completed+' of '+c.roadmap.total+' current roadmap milestones checked by you.');
 if(!c.role)improvements.push('Explore a direction at your own pace. A target role is optional.');
 if(c.skillGap==='READY'&&Array.isArray(evidence.skillGap?.prioritySkills)&&evidence.skillGap.prioritySkills.length)improvements.push('Review the current role rubric priorities: '+evidence.skillGap.prioritySkills.slice(0,3).map(x=>bounded(x,80)).filter(Boolean).join(', ')+'.');
 if(c.applications===null)improvements.push('Application records are unavailable; no interview or application outcome is inferred.');
 let tasks=arr(plan?.actions).map(a=>taskFrom(a,c,hosted));
 const requestedPath=pathByPriority[priority.id];
 if(requestedPath&&!(hosted&&['/jobs','/internships','/internships?mode=analyze','/project-intelligence'].includes(requestedPath))){
  const first=tasks[0];if(first){const tailored={...first,id:'chosen-'+priority.id,title:priority.label,reason:priority.description,path:requestedPath};tasks=[tailored,...tasks.filter(t=>t.path!==requestedPath&&t.id!==first.id)];}
 }
 tasks=[...new Map(tasks.map(t=>[t.path,t])).values()].slice(0,3);
 const explicit=Number.isInteger(options.minutes)&&options.minutes>=0&&options.minutes<=2400?options.minutes:null;
 const budget=explicit??(c.weeklyHours===null?null:c.weeklyHours*60);
 if(budget===0)tasks=[];
 else if(budget!==null){let remaining=budget;tasks=tasks.flatMap(t=>{if(remaining<5)return [];const minutes=Math.min(t.minutes,remaining);remaining-=minutes;return [{...t,minutes}];});}
 else tasks=tasks.map(t=>({...t,minutes:null}));
 tasks=tasks.map((t,i)=>({...t,priority:i===0?'START_NOW':i===1?'NEXT':'LATER'}));
 return finish({...base,status:budget===0?'PAUSED':'READY',strengths,improvements,tasks,weeklyMinutes:budget,nextAction:tasks[0]||null},priority);
}

function finish(result,priority){
 const c=result.profileContext;
 const summary=[c.year,c.role,c.goal!=='Not specified'?c.goal:null,c.weeklyHours===null?null:c.weeklyHours+' hours per week recorded'].filter(Boolean).join(' · ')||'General preparation; profile context unavailable or not specified.';
 const reason=result.status==='PAUSED'?'No study time was recorded for this plan. Revisit these optional ideas when ready.':result.nextAction?.reason||'Choose a small next step at your own pace.';
 const tasks=result.tasks.map(t=>({...t,title:bounded(t.title,150),reason:bounded(t.reason,500),outcome:bounded(t.outcome,400)}));
 const strengths=result.strengths.slice(0,8).map(v=>bounded(v,300)),improvements=result.improvements.slice(0,8).map(v=>bounded(v,300));
 return {...result,tasks,strengths,improvements,nextAction:tasks[0]||null,
  plan:{priority:priority.id,title:priority.label,summary:bounded(summary,1000),reason:bounded(reason,800),strengths,improvements,tasks}};
}
