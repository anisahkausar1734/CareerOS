import {trackerDate,trackerInsights,applicationType} from './applicationTracker.js';
import {resolvePracticeRole} from './interviewBank.js';
import {canonicalProjectRole} from './projectIntelligence.js';
import {nextGoalLabel} from './nextGoals.js';

export const PROGRESS_PURPOSES=Object.freeze(['GENERAL','INDUSTRY_INTERNSHIP','RESEARCH_INTERNSHIP','CAMPUS_PLACEMENT','GRADUATE_JOB','HIGHER_STUDIES','OTHER']);
const text=v=>typeof v==='string'?v.trim():'';
const arr=v=>Array.isArray(v)?v:[];
const known=(state,k)=>state?.[k]?.available===true;
const read=(state,k)=>known(state,k)?state[k].value:null;
const unique=(rows,id='id')=>{const seen=new Set();return arr(rows).filter(r=>r&&typeof r[id]==='string'&&r[id]&&!seen.has(r[id])&&seen.add(r[id]));};
const bounded=(v,max=120)=>text(v).slice(0,max);
const integer=v=>Number.isSafeInteger(v)&&v>=0?v:null;
const paths={skills:'/skill-gap',learning:'/roadmap',projects:'/projects',resume:'/resume-center',interviews:'/interview-prep',applications:'/application-tracker',goals:'/copilot?tab=guidance'};
function indiaDate(date){const p=new Intl.DateTimeFormat('en-IN',{timeZone:'Asia/Kolkata',year:'numeric',month:'2-digit',day:'2-digit'}).formatToParts(date);return ['year','month','day'].map(t=>p.find(x=>x.type===t)?.value).join('-');}
export const progressToday=()=>indiaDate(new Date());
export function progressEventDate(value){
 if(trackerDate(value))return value;
 if(typeof value!=='string'||!/^\d{4}-\d{2}-\d{2}T\d{2}:\d{2}(?::\d{2}(?:\.\d{1,9})?)?(?:Z|[+-]\d{2}:\d{2})?$/.test(value)||!trackerDate(value.slice(0,10)))return null;
 const date=new Date(value);if(!Number.isFinite(date.valueOf()))return null;
 // LocalDateTime DTOs have no timezone and keep their recorded calendar day.
 return /(?:Z|[+-]\d{2}:\d{2})$/.test(value)?trackerDate(indiaDate(date)):value.slice(0,10);
}
function shift(day,n){const d=new Date(day+'T00:00:00Z');d.setUTCDate(d.getUTCDate()+n);return d.toISOString().slice(0,10);}
export function progressDateRange({period='30',start,end,today=progressToday()}={}){
 const now=trackerDate(today)||progressToday(),p=String(period).toUpperCase().replace(/^LAST_?/,'').replace(/_?DAYS?$/,'');
 if(p==='ALL'||p==='ALL_TIME')return {label:'All recorded history',start:null,end:now,valid:true};
 if(p==='CUSTOM'){
  const a=trackerDate(start),b=trackerDate(end);
  return {label:'Custom date range',start:a,end:b,valid:!!a&&!!b&&a<=b&&b<=now};
 }
 if(['7','30','90'].includes(p))return {label:'Last '+p+' days',start:shift(now,-(+p-1)),end:now,valid:true};
 // Semester/academic-year bounds require user-supplied actual dates.
 return {label:'Choose recorded date range',start:null,end:null,valid:false};
}
export function progressTimeline(state){
 const out=[],seen=new Set();
 const push=(id,date,category,title,detail,path=paths[category])=>{
  const day=progressEventDate(date);if(!day||seen.has(id))return;seen.add(id);out.push({id,date:day,category,title,detail,path});
 };
 if(known(state,'projects'))for(const r of unique(read(state,'projects'))){
  push('project:'+r.id+':created',r.createdAt,'projects','Project added',bounded(r.projectName)||'Private project record');
  if(r.publicEvidence?.fetchedAt)push('project:'+r.id+':review:'+r.publicEvidence.fetchedAt,r.publicEvidence.fetchedAt,'projects','Public repository evidence reviewed',bounded(r.projectName)||'Private project record','/project-intelligence');
 }
 const resume=read(state,'resume');
 if(resume?.uploadedAt&&resume?.documentEvidence?.hasPdf===true)push('resume:primary:'+resume.uploadedAt,resume.uploadedAt,'resume','Current Resume PDF saved','Current document version; not a review completion date.');
 if(known(state,'resumePortfolio'))for(const r of unique(read(state,'resumePortfolio'),'recordId'))push('resume:portfolio:'+r.recordId,r.uploadedAt,'resume',r.kind==='REFINED'?'Refined Resume version saved':'Additional Resume PDF saved','Private saved version; not a review completion date.');
 if(known(state,'interviews'))for(const r of unique(read(state,'interviews'))){
  if(r.status==='COMPLETED')push('interview:'+r.id+':completed',r.completedAt,'interviews',r.mode==='SIMULATION'?'Interview simulation completed':'Guided interview practice completed',r.mode==='SIMULATION'?'Self-practice, not employer interview.':'Authored questions and self-review, not employer evaluation.');
 }
 if(known(state,'applications'))for(const r of unique(read(state,'applications'))){
  const label=bounded(r.role)||'Tracked opportunity';
  push('application:'+r.id+':saved',r.savedDate,'applications','Opportunity recorded',label);
  const submitted=trackerDate(r.applicationDate);
  if(submitted)push('application:'+r.id+':submission',submitted,'applications','Application date recorded',label);
  // One event per recorded status/day. Do not re-create a submission date from
  // an inferred funnel, and distinguish status entry from an actual event.
  for(const h of arr(r.statusHistory)){
   const date=progressEventDate(h?.at),to=text(h?.to);
   if(!date||h?.from===h?.to||to==='APPLIED'&&submitted===date)continue;
   const names={APPLIED:'Marked applied',SHORTLISTED:'Marked shortlisted',INTERVIEW:'Interview status recorded',INTERVIEW_COMPLETED:'Marked interview completed',OFFER:'Offer status recorded',ACCEPTED:'Marked offer accepted',JOINED:'Marked joined',REJECTED:'Marked rejected',WITHDRAWN:'Marked withdrawn',PPO:'Pre-placement offer status recorded',INTERNSHIP_COMPLETED:'Marked internship completed'};
   if(names[to])push('application:'+r.id+':'+to+':'+date,date,'applications',names[to],label);
  }
 }
 const plans=read(state,'plans');
 for(const r of unique(Array.isArray(plans)?plans:plans?.plan?[plans]:[]))push('plan:'+r.id+':created',r.createdAt,'goals','Guided plan saved','Private plan created; individual completion dates are not available.');
 return out.sort((a,b)=>b.date.localeCompare(a.date)||a.id.localeCompare(b.id));
}
export function progressTrend(events,range,category='ALL'){
 if(!range?.valid)return [];
 const counts=new Map();
 for(const e of arr(events))if((category==='ALL'||e.category===category)&&(!range.start||e.date>=range.start)&&e.date<=range.end)counts.set(e.date,(counts.get(e.date)||0)+1);
 // Show observed event days only. Empty days are not evidence of inactivity.
 return [...counts].sort(([a],[b])=>a.localeCompare(b)).map(([date,count])=>({date,count}));
}
const countOrNull=(isKnown,rows,fn=()=>true)=>isKnown?rows.filter(fn).length:null;
const metric=(id,label,value,total,unit,detail,path)=>({id,label,value,total,unit,detail,path});
const dimension=(id,label,status,detail,path)=>({id,label,status,detail,path});
function observationMetric(observation,key){return integer(observation?.metrics?.[key]);}
export function compareProgressObservations(current,previous,key){
 if(!current||!previous||!progressEventDate(current.observedAt)||!progressEventDate(previous.observedAt)||Date.parse(current.observedAt)<=Date.parse(previous.observedAt)||current.definitionVersion!==previous.definitionVersion||!current.comparisonKey||current.comparisonKey!==previous.comparisonKey)return null;
 if(/^roadmap/.test(key)&&(!current.roadmapKey||current.roadmapKey!==previous.roadmapKey))return null;
 const a=observationMetric(current,key),b=observationMetric(previous,key);if(a===null||b===null)return null;
 return {current:a,previous:b,change:a-b,observedAt:current.observedAt,previousObservedAt:previous.observedAt};
}
export function progressReport(state={},options={}){
 const profile=read(state,'profile'),skill=read(state,'skill'),roadmap=read(state,'roadmap'),resume=read(state,'resume');
 const projects=unique(read(state,'projects')),applications=unique(read(state,'applications')),portfolio=unique(read(state,'resumePortfolio'),'recordId'),interviews=unique(read(state,'interviews'));
 const rawPlans=read(state,'plans'),plans=unique(Array.isArray(rawPlans)?rawPlans:rawPlans?.plan?[rawPlans]:[]);
 const role=profile&&!profile.exploring?bounded(profile.dreamRole):null,requestedRole=text(options.role)||role;
 const roleKey=v=>{const raw=text(v);return text(resolvePracticeRole(raw)?.label||canonicalProjectRole(raw)||raw).toLowerCase();};
 const sameRole=!!role&&!!requestedRole&&roleKey(role)===roleKey(requestedRole);
 const purpose=PROGRESS_PURPOSES.includes(options.purpose)?options.purpose:'GENERAL';
 const context={role:requestedRole||null,currentRole:role||null,roleComparable:sameRole,year:bounded(profile?.currentYear)||null,branch:bounded(profile?.branch)||null,goal:profile?nextGoalLabel(profile.nextGoal):null,purpose};
 const skills=known(state,'profile')&&Array.isArray(profile?.skills)?new Set(profile.skills.filter(x=>typeof x==='string'&&x.trim()).map(x=>x.trim().toLowerCase())).size:null;
 const assessed=sameRole&&skill?.analysisStatus==='READY'&&roleKey(skill.targetRole)===roleKey(requestedRole)&&Array.isArray(skill.matchedSkills)&&Array.isArray(skill.missingSkills);
 const matched=assessed?skill.matchedSkills.length:null,requirements=assessed?matched+skill.missingSkills.length:null;
 const road=sameRole&&roadmap?.status==='READY'&&roleKey(roadmap.targetRole)===roleKey(requestedRole)&&Array.isArray(roadmap.milestones)&&roadmap.milestones.every(x=>typeof x?.completed==='boolean');
 const roadTotal=road?roadmap.milestones.length:null,roadChecked=road?roadmap.milestones.filter(x=>x.completed).length:null;
 const completed=countOrNull(known(state,'projects'),projects,p=>p.status==='COMPLETED'),reviewed=countOrNull(known(state,'projects'),projects,p=>!!p.publicEvidence?.fetchedAt);
 const primary=resume?.documentEvidence?.hasPdf===true?1:resume?.status==='RESUME_REQUIRED'?0:null;
 const resumes=primary!==null&&known(state,'resumePortfolio')?primary+portfolio.length:null;
 const interviewDone=countOrNull(known(state,'interviews'),interviews,i=>i.status==='COMPLETED'),simulations=countOrNull(known(state,'interviews'),interviews,i=>i.status==='COMPLETED'&&i.mode==='SIMULATION');
 const observedSessions=known(state,'interviews')?interviews.filter(i=>i.status==='COMPLETED').map(i=>{
  const s=i.summary||{},total=integer(s.total),objectiveAnswered=integer(s.objectiveAnswered),writtenAnswered=integer(s.writtenAnswered),selfReviewed=integer(s.selfReviewed);
  return {id:i.id,role:bounded(i.context?.role)||null,level:bounded(i.context?.level)||null,mode:i.mode,bankVersion:bounded(i.bankVersion)||null,completedAt:progressEventDate(i.completedAt),
   total,objectiveAnswered,objectiveCorrect:i.bankVersion==='interview-practice-v1'&&objectiveAnswered!==null&&integer(s.objectiveCorrect)!==null&&s.objectiveCorrect<=objectiveAnswered?s.objectiveCorrect:null,
   writtenAnswered,writtenSelfReviewed:writtenAnswered!==null&&selfReviewed!==null&&selfReviewed<=writtenAnswered?selfReviewed:null};
 }):null;
 const explicitApplied=countOrNull(known(state,'applications'),applications,a=>!!trackerDate(a.applicationDate));
 const insight=known(state,'applications')?trackerInsights(applications):null;
 const planTasks=known(state,'plans')?plans.flatMap(p=>arr(p.plan?.tasks)):null,planDone=planTasks?planTasks.filter(t=>t.status==='COMPLETED').length:null;
 const metrics=[
 metric('roadmap','Roadmap milestones',roadChecked,roadTotal,'checked','Current reviewed role milestones checked by you, not verified mastery.',paths.learning),
 metric('skills','Recorded skills',skills,null,'labels','Self-reported practiced skills; not assessed proficiency.',paths.skills),
 metric('projects','Projects marked complete',completed,known(state,'projects')?projects.length:null,'projects','Recorded status, not validated project quality.',paths.projects),
 metric('resume','Saved Resume PDFs',resumes,null,'versions','Current surviving owned PDFs; not review or quality scores.',paths.resume),
 metric('interviews','Completed practice sessions',interviewDone,null,'sessions','Guided and simulation practice, not employer interviews.',paths.interviews),
 metric('applications','Applications with dates',explicitApplied,null,'applications','Actual recorded application dates only; not verified submissions.',paths.applications)
 ];
 const dimensions=[
 dimension('technical','Technical preparation',assessed?'EVIDENCE_AVAILABLE':'NOT_ASSESSED',assessed?matched+' of '+requirements+' current role-rubric labels matched by declared skills.':'No comparable reviewed role rubric is available for this selection.',paths.skills),
 dimension('projects','Practical project evidence',completed===null?'UNAVAILABLE':'RECORDED',completed===null?'Project records unavailable.':completed+' marked complete; '+reviewed+' have a saved public evidence review. Quality is not assessed.',paths.projects),
 dimension('resume','Resume preparation',resume?.status==='READY'?'EVIDENCE_AVAILABLE':primary===0?'NOT_RECORDED':'NOT_ASSESSED',resume?.status==='READY'?'Text review is available. No employer or quality score inferred.':primary===0?'No current PDF recorded; optional preparation.':'Document review unavailable or not comparable.',paths.resume),
 dimension('interviews','Interview preparation',interviewDone===null?'UNAVAILABLE':'RECORDED',interviewDone===null?'Practice records unavailable.':interviewDone+' completed authored practice sessions, including '+simulations+' simulations. Written answers remain self-reviewed.',paths.interviews),
 dimension('applications','Application preparation',explicitApplied===null?'UNAVAILABLE':'RECORDED',explicitApplied===null?'Tracker unavailable.':explicitApplied+' applications have a recorded application date. Eligibility and hiring outcomes not inferred.',paths.applications),
 dimension('learning','Learning and plans',roadChecked===null&&planDone===null?'NOT_ASSESSED':'RECORDED',[roadChecked===null?null:roadChecked+' / '+roadTotal+' roadmap checks',planDone===null?null:planDone+' / '+planTasks.length+' guided tasks checked'].filter(Boolean).join(' · ')||'No comparable learning record loaded.',paths.learning)
 ];
 const allTimeline=progressTimeline(state),period=progressDateRange(options),category=options.category||'ALL';
 const timeline=period.valid?allTimeline.filter(e=>(category==='ALL'||category===e.category)&&(!period.start||e.date>=period.start)&&e.date<=period.end):[];
 const trend=progressTrend(allTimeline,period,category);
 const breakdowns={skills:{recorded:skills,matched,total:requirements},projects:{recorded:known(state,'projects')?projects.length:null,completed,reviewed},resume:{saved:resumes,primary,additional:known(state,'resumePortfolio')?portfolio.length:null},interviews:{recorded:known(state,'interviews')?interviews.length:null,completed:interviewDone,simulations,observedSessions},applications:{recorded:known(state,'applications')?applications.length:null,explicitApplied,insights:insight,types:known(state,'applications')?Object.fromEntries(['INTERNSHIP','JOB','OTHER','UNKNOWN'].map(t=>[t,applications.filter(a=>applicationType(a)===t).length])):null},goals:{saved:known(state,'plans')?plans.length:null,tasks:planTasks?.length??null,completed:planDone}};
 const strengths=[],improvements=[];
 const add=(target,label,detail,path)=>target.push({label,detail,path});
 if(skills>0)add(strengths,'Recorded technical starting point',skills+' practiced skill labels recorded by you.',paths.skills);
 if(completed>0)add(strengths,'Documented project activity',completed+' projects marked complete by you.',paths.projects);
 if(interviewDone>0)add(strengths,'Interview practice recorded',interviewDone+' completed authored sessions.',paths.interviews);
 if(roadChecked>0)add(strengths,'Learning milestones checked',roadChecked+' self-reported current roadmap checks.',paths.learning);
 if(assessed&&matched<requirements)add(improvements,'Review role-rubric gaps','Unmatched declared requirements are not proven skill deficiencies.',paths.skills);
 if(roadTotal!==null&&roadChecked<roadTotal)add(improvements,'Continue your current roadmap','Choose one unchecked milestone.',paths.learning);
 if(completed===0)add(improvements,'Document practical work','Add or improve a genuine project when ready.',paths.projects);
 if(primary===0)add(improvements,'Consider a Resume draft','Optional; document truthful skills and work.','/resume-center?view=builder');
 if(interviewDone===0)add(improvements,'Try a practice session','Choose an authored topic that fits your current goal.',paths.interviews);
 // Give direction, not a second task manager. Unknown evidence never becomes a gap.
 const dimensionOrder=purpose==='HIGHER_STUDIES'||purpose==='RESEARCH_INTERNSHIP'?['learning','projects','technical','resume','interviews','applications']:
  purpose==='CAMPUS_PLACEMENT'||purpose==='GRADUATE_JOB'?['applications','interviews','resume','technical','projects','learning']:
  purpose==='INDUSTRY_INTERNSHIP'?['technical','projects','resume','applications','interviews','learning']:['technical','projects','resume','interviews','applications','learning'];
 const actionOrder=dimensionOrder.map(k=>k==='technical'?paths.skills:k==='learning'?paths.learning:paths[k]);
 const relevance=value=>{const i=actionOrder.findIndex(p=>p&&value.path.startsWith(p));return i<0?99:i;};
 dimensions.sort((a,b)=>dimensionOrder.indexOf(a.id)-dimensionOrder.indexOf(b.id));
 const actions=[...improvements].sort((a,b)=>relevance(a)-relevance(b)).slice(0,4);
 const unavailable=['profile','skill','roadmap','resume','projects','applications','resumePortfolio','interviews','plans'].filter(k=>!known(state,k));
 return {context,period,metrics,dimensions,timeline,trend,breakdowns,strengths,improvements,actions,unavailable,historyNote:'Recorded surviving dated events only. No completion date is inferred from an update or current status.'};
}
