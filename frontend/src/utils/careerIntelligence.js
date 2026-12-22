export const evidenceEndpoints=Object.freeze({
 skill:"/api/career/skill-gap/me",
 roadmap:"/api/roadmap/me",
 resume:"/api/resume-analysis/me",
 projects:"/api/portfolio/me",
 applications:"/api/applications/me"
});
const list=x=>Array.isArray(x)?x:[];
export function percent(value){return typeof value==="number"&&Number.isFinite(value)&&value>=0&&value<=100?value:null;}
export function formatPercent(value){return percent(value)==null?"Not assessed":value+"%";}
export async function loadCareerEvidence(get){
 const entries=Object.entries(evidenceEndpoints);
 const outcomes=await Promise.allSettled(entries.map(([,path])=>Promise.resolve().then(()=>get(path))));
 return Object.fromEntries(entries.map(([key],i)=>{
   const result=outcomes[i];
   if(result.status==="rejected")return [key,{available:false,value:null}];
   const value=result.value;
   const valid=key==="projects"||key==="applications"?Array.isArray(value):value&&typeof value==="object"&&!Array.isArray(value)&&typeof (key==="skill"?value.analysisStatus:value.status)==="string";
   return [key,{available:Boolean(valid),value:valid?value:null}];
 }));
}
function available(state,key){return state?.[key]?.available===true;}
export function careerPresentation(state){
 const skill=available(state,"skill")?state.skill.value:null;
 const roadmap=available(state,"roadmap")?state.roadmap.value:null;
 const resume=available(state,"resume")?state.resume.value:null;
 const projects=available(state,"projects")?state.projects.value:null;
 const applications=available(state,"applications")?state.applications.value:null;
 const skillReady=skill?.analysisStatus==="READY",roadmapReady=roadmap?.status==="READY",resumeReady=resume?.status==="READY";
 const role=skill?.targetRole?.trim()||resume?.targetRole?.trim()||roadmap?.targetRole?.trim()||(skill||resume||roadmap?"Not selected":"Not loaded");
 const metrics={
   skill:skillReady?percent(skill.skillMatchPercentage):null,
   roadmap:roadmapReady?percent(roadmap.completionPercentage):null,
   review:resumeReady?percent(resume.reviewScore):null,
   role:resumeReady?percent(resume.roleCoverage):null,
   declared:resumeReady?percent(resume.profileCoverage):null
 };
 const recorded=projects==null?null:projects.length;
 const completed=projects==null?null:projects.filter(p=>p.status==="COMPLETED").length;
 const count=status=>applications==null?null:applications.filter(a=>a.status?.toUpperCase()===status).length;
 const priority=skillReady?list(skill.prioritySkills):[],missing=skillReady?list(skill.missingSkills):[],matched=skillReady?list(skill.matchedSkills):[],declaredSkills=list(skill?.currentSkills);
 const checks=resumeReady?list(resume.checklist):[],detected=resumeReady?checks.filter(c=>c.found===true).length:null;
 const highlights=[];
 if(skillReady&&matched.length)highlights.push(matched.length+" role rubric requirements matched by declared skills.");
 if(resumeReady)highlights.push(detected+" of "+checks.length+" document checklist signals detected.");
 if(completed!=null)highlights.push(completed+" of "+recorded+" private projects marked completed.");
 const attention=[];
 if(skillReady&&priority.length)attention.push("Practice "+priority.join(", ")+" in foundation-first order.");
 else if(skill&&!skillReady)attention.push(skill.scoreExplanation||"Update your profile for role-based guidance.");
 if(resumeReady&&resume.gaps?.length)attention.push(resume.gaps[0]);else if(resume&&!resumeReady)attention.push(resume.message||"Review unavailable until a text PDF is uploaded.");
 if(roadmap&&!roadmapReady)attention.push(roadmap.message||"Complete the profile to view roadmap.");
 const next=roadmapReady?roadmap.nextAction||"Review your current milestones.":skillReady&&priority.length?"Practice "+priority[0]+".":skill&&!skillReady?"Update your target role and practiced skills.":resumeReady?resume.nextMilestone||"Review your resume evidence.":"Open your career roadmap and review the current inputs.";
 const unavailable=Object.keys(evidenceEndpoints).filter(key=>!available(state,key));
 return {role,stage:resume?(resume.academicStage||"Not provided"):"Not loaded",metrics,skillReady,roadmapReady,resumeReady,skill,roadmap,resume,recorded,completed,total:applications==null?null:applications.length,saved:count("SAVED"),applied:count("APPLIED"),interview:count("INTERVIEW"),offer:count("OFFER"),accepted:count("ACCEPTED"),priority,missing,matched,declaredSkills,checks,detected,highlights,attention,next,unavailable,
 summary:"Current account evidence for "+role+". These are separate document, skill-rubric, milestone and self-reported record signals. They are not a combined career readiness or hiring probability score."};
}
