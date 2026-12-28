import {evidenceEndpoints} from "./careerIntelligence.js";
export const progressEndpoints=email=>({profile:"/api/student-profile/"+encodeURIComponent(email),...evidenceEndpoints});
const count=list=>Array.isArray(list)?list.length:null;
const known=(state,key)=>state?.[key]?.available===true;
function read(state,key){return known(state,key)?state[key].value:null}
export function progressEvidence(key,value){
 const valid=key==="projects"||key==="applications"?Array.isArray(value):
 value&&typeof value==="object"&&!Array.isArray(value)&&(key==="profile"?typeof value.fullName==="string":typeof (key==="skill"?value.analysisStatus:value.status)==="string");
 return {available:Boolean(valid),value:valid?value:null};
}
export function progressPresentation(state){
 const profile=read(state,"profile"),skill=read(state,"skill"),roadmap=read(state,"roadmap"),resume=read(state,"resume"),projects=read(state,"projects"),applications=read(state,"applications");
 const steps=roadmap?.status==="READY"&&Array.isArray(roadmap.milestones)&&roadmap.milestones.every(m=>typeof m?.completed==="boolean")?roadmap.milestones:null;
 const total=steps?.length??null,checked=steps?steps.filter(m=>m.completed).length:null;
 const execution=total>0?Math.round(100*checked/total):null;
 const checks=resume?.status==="READY"&&Array.isArray(resume.checklist)?resume.checklist:null;
 const detected=checks?checks.filter(c=>c?.found===true).length:null;
 const recorded=count(projects),projectDone=projects?projects.filter(p=>p?.status==="COMPLETED").length:null;
 const tracked=count(applications),applied=applications?applications.filter(a=>a?.status==="APPLIED").length:null;
 const readySkill=skill?.analysisStatus==="READY";
 const stage=(key,title,path,status,detail,done=false)=>({key,title,path,status,detail,done});
 const unknown=(key,title,path)=>stage(key,title,path,state?.[key]?"Not loaded":"Loading…","Evidence is unavailable; no completion inferred.");
 const milestones=[
  profile?stage("profile","Student profile","/profile/edit",profile.exploring||!profile.dreamRole?"Exploring":"Target role selected",profile.exploring||!profile.dreamRole?"Choosing a direction is optional. Add interests and practiced skills when ready.":"Goal and preferences recorded privately.",true):state?.profile?.missing?stage("profile","Student profile","/profile-setup","No profile yet","Set up your private profile; a target role is optional."):unknown("profile","Student profile","/profile/edit"),
  skill?stage("skill","Skill Gap Analysis","/skill-gap",readySkill?"Review available":"Not assessed",readySkill?"Role checklist compared with declared skills. Not proof of mastery.":skill.scoreExplanation||"Choose a supported role and declare practiced skills.",readySkill):unknown("skill","Skill Gap Analysis","/skill-gap"),
  roadmap?stage("roadmap","Career Roadmap","/roadmap",total==null?"Not assessed":total===0?"No current milestones":checked+" / "+total+" checked",steps?"Current role steps checked by you.":"Select a supported role and review the roadmap.",total>0&&checked===total):unknown("roadmap","Career Roadmap","/roadmap"),
  resume?stage("resume","Resume Optimization","/resume-center",checks?"Document reviewed":resume.status==="RESUME_REQUIRED"?"No PDF uploaded":"Review unavailable",checks?detected+" / "+checks.length+" text signals detected; not recruiter feedback.":resume.message||"A readable private PDF is optional.",Boolean(checks)):unknown("resume","Resume Optimization","/resume-center"),
  projects?stage("projects","Project Intelligence","/projects",recorded===0?"No projects recorded":projectDone+" / "+recorded+" marked complete","Private self-reported project records.",projectDone>0):unknown("projects","Project Intelligence","/projects"),
  applications?stage("applications","Opportunity Tracking","/application-tracker",tracked===0?"No opportunities tracked":tracked+" tracked",applied+" currently marked APPLIED by you; CareerOS does not verify submissions.",tracked>0):unknown("applications","Opportunity Tracking","/application-tracker")
 ];
 return {role:profile?(profile.exploring||!profile.dreamRole?"Finding my direction":profile.dreamRole):state?.profile?.missing?"Not set":"Not loaded",year:profile?.currentYear||"Not specified",total,checked,execution,steps,detected,checkTotal:checks?.length??null,recorded,projectDone,tracked,applied,matched:readySkill?count(skill.matchedSkills):null,milestones,
 unavailable:["profile",...Object.keys(evidenceEndpoints)].filter(key=>state?.[key]&&!known(state,key)&&!state[key].missing)};
}
