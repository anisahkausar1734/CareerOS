import {guidanceTiming} from "./guidanceTiming.js";
import {nextGoal} from "./nextGoals.js";
const stages={"1st Year":"Explore foundations","2nd Year":"Build core skills","3rd Year":"Build career evidence","4th Year":"Prepare for applications"};
const action=(id,title,reason,path,minutes)=>({id,title,reason,path,minutes});
// The profile flag may be stale after document deletion or upload. Only the
// reviewed current primary-document response can establish presence or absence.
export function resumePresence(review){
 if(typeof review?.documentEvidence?.hasPdf==="boolean")return review.documentEvidence.hasPdf?"PRESENT":"ABSENT";
 if(review?.status==="RESUME_REQUIRED")return review.uploadedAt?"UNKNOWN":"ABSENT";
 if(review?.status==="READY"||review?.status==="TEXT_UNAVAILABLE")return "PRESENT";
 return "UNKNOWN";
}
export function yearAwarePlan(profile,evidence={},options={}){
 if(!profile)return null;
 const year=Object.hasOwn(stages,profile.currentYear)?profile.currentYear:"Unknown";
 const exploring=profile.exploring===true||!profile.dreamRole?.trim();
 const hours=Number.isInteger(profile.weeklyHours)&&profile.weeklyHours>=0&&profile.weeklyHours<=40?profile.weeklyHours:null;
 const skillGap=evidence.skillGap,roadmap=evidence.roadmap,projects=evidence.projects,applications=evidence.applications,resume=evidence.resume;
 const resumeState=resumePresence(resume);
 const hasSkills=Array.isArray(profile.skills)&&profile.skills.some(s=>typeof s==="string"&&s.trim());
 const late=year==="3rd Year"||year==="4th Year";
 const tasks=[];
 const interest=Array.isArray(profile.interests)?profile.interests.find(x=>typeof x==="string"&&x.trim()):null;
 const add=(...args)=>{if(!tasks.some(t=>t.id===args[0]||t.path===args[3]))tasks.push(action(...args))};
 const learn=()=>add("learn","Practice with Learning Resources","Use the learning order and roadmap to pick one topic, read the reviewed resources, try an exercise and explain it in your own words. Checked steps are not proof of mastery.","/resources",45);
 const compare=()=>add("compare","Explore career directions",interest?"Start with your interest in "+interest+": browse reviewed pathways, shortlist directions and try a small starter task.":"Browse reviewed pathways in Career Explorer, try a small task and note what you enjoy. Choose or compare roles only when ready.","/career-explorer",30);
 const profileAction=()=>add("profile","Update your starting point","Record what you actually know, a target if you have one, and available study time.","/profile/edit",10);
 const project=()=>add("project",Array.isArray(projects)&&projects.length?"Strengthen one project":"Plan a small portfolio project",Array.isArray(projects)&&projects.length?"Choose a project and document one improvement with evidence.":"Pick one problem you care about; write a small scope and record it privately.","/projects",45);
 const cv=()=>{
   if(options.hosted){add("resume","Create a fictional Resume draft","Draft a fictional Resume in the browser without uploading a PDF.","/resume-center?view=builder",30);return;}
   if(resumeState==="PRESENT"){add("resume","Review your Resume",resume?.status==="READY"?"Use the document checklist to improve one concrete bullet.":"Review the private document and check what the text extraction can assess.","/resume-center",30);return;}
   if(resumeState==="ABSENT"){add("resume","Create a first Resume draft","Record skills and projects honestly; uploading a PDF is optional.","/resume-center?view=builder",30);return;}
   add("resume","Open Resume Centre","Current document presence could not be confirmed. Open the Resume Centre to inspect your existing records or choose a draft.","/resume-center",30);
 };
 const prep=()=>add("prep",roadmap?.status==="UNSUPPORTED_ROLE"?"Review available interview practice":"Practice one interview question",roadmap?.status==="UNSUPPORTED_ROLE"?"Your saved goal has no reviewed role checklist here. Browse supported practice topics or prepare general questions relevant to your own field.":"Try a role-specific question aloud before revealing the hint or answer checkpoints.","/interview-prep",30);
 const opportunity=()=>add("opportunity",Array.isArray(applications)&&applications.length?"Review your applications":options.hosted?"Practice opportunity tracking":"Explore relevant openings",Array.isArray(applications)&&applications.length?"Review your own tracker and choose a follow-up or next application.":options.hosted?"Record a fictional opportunity and practice managing its status. No live search or application is made.":"Look at requirements for one listing. Searching is manual and applying is your decision.",options.hosted||Array.isArray(applications)&&applications.length?"/application-tracker":year==="4th Year"?"/jobs":"/internships",30);
 const gap=()=>add("gap","Review your role skill gaps",skillGap?.analysisStatus==="SKILLS_REQUIRED"?"Start at Skill Gap to see what the role requires. Add only skills you have actually practiced when you are ready; missing declarations are not a score.":"Start with Skill Gap to see what's missing, which fundamentals come first and the learning order. Save the reviewed current report if you want the guide to remember it; saving is not a test of proficiency.","/skill-gap",20);
 const roadmapReady=roadmap?.status==="READY"&&Array.isArray(roadmap.milestones);
 const roadmapDone=roadmapReady&&roadmap.milestones.length>0&&Number.isInteger(roadmap.completedCount)&&roadmap.completedCount===roadmap.milestones.length;
 const gapUnavailableWithProgress=skillGap?.analysisStatus==="SKILLS_REQUIRED"&&roadmapReady&&Number.isInteger(roadmap.completedCount)&&roadmap.completedCount>0&&roadmap.completedCount<=roadmap.milestones.length&&(!skillGap.targetRole||!roadmap.targetRole||skillGap.targetRole===roadmap.targetRole);
 const gapSaved=skillGap?.analysisStatus==="READY"&&skillGap.saved===true&&typeof skillGap.targetRole==="string"&&!!skillGap.targetRole&&(!roadmap?.targetRole||skillGap.targetRole===roadmap.targetRole);
 const advance=()=>add("roadmap",roadmapDone?"Review your checked roadmap":"Work on the next roadmap milestone",roadmapDone?"Your current milestones are checked by you. Review the plan or revisit practice; this does not certify your skills.":roadmapReady?"Turn the current skill gaps into ordered milestones. Use Learning Resources for the next practical task.":"Open the roadmap to see an ordered plan if available for your role. It uses your declared skills, not predictions.","/roadmap",45);
 // A deliberate request selects the same existing action factories as the default plan.
 // Do not create a parallel score, role inference or separate learning engine.
 const roleUnavailable=exploring||roadmap?.status==="UNSUPPORTED_ROLE"||skillGap?.analysisStatus==="UNSUPPORTED_ROLE";
 const study=()=>add("study","Clarify your higher-studies direction","Record subjects or research interests you enjoy. CareerOS does not evaluate university admissions, eligibility or scholarships; check official requirements independently.","/profile/edit",20);
 // The normal selected-role journey follows actual current report and milestone evidence.
 // GET returning READY is not proof that the learner reviewed/saved a current report.
 const sequence=()=>{
   if(roleUnavailable){compare();return;}
   if(!gapSaved&&!gapUnavailableWithProgress){gap();advance();learn();return;}
   if(!roadmapDone)advance();
   learn();
 };
 const preferred={
   compare,profile:profileAction,project,resume:cv,prep,opportunity,study,
   gap:sequence,
   roadmap:()=>roleUnavailable?compare():advance(),
   learn:()=>roleUnavailable?compare():learn()
 };
 // Explicit requested feature stays first; a saved goal does not override the normal learning sequence.
 if(Object.hasOwn(preferred,options.priority))preferred[options.priority]();
 sequence();
 const savedPriority=nextGoal(profile.nextGoal)?.priority;
 if(savedPriority&&!["compare","gap","roadmap","learn"].includes(savedPriority)&&Object.hasOwn(preferred,savedPriority))preferred[savedPriority]();
 if(savedPriority==="study"){project();cv();}
 if(exploring||roleUnavailable){
   if(!hasSkills)profileAction();
   if(late){project();if(year==="4th Year")prep();else cv();}
   else {project();profileAction();}
 }else{
   if(year==="4th Year"){if(resumeState!=="PRESENT"||options.hosted)cv();opportunity();prep();}
   else if(year==="3rd Year"){project();if(resumeState!=="PRESENT"||options.hosted)cv();opportunity();}
   else {project();if(!hasSkills)profileAction();}
   cv();prep();profileAction();
 }
 // Availability establishes a suggested time budget, never a restriction.
 const selected=tasks.slice(0,3);
 const budget=hours===null?null:hours*60;
 const minutes=budget===null?null:Math.floor(budget/Math.max(1,selected.length)/5)*5;
 return {year,stage:stages[year]||"Choose your starting point",goal:exploring?"Finding my direction":profile.dreamRole,exploring,hours,nextGoal:nextGoal(profile.nextGoal)?.label||null,timing:guidanceTiming(profile,options.calendarYear),
 actions:selected.map(t=>({...t,minutes:minutes===null?t.minutes:Math.min(t.minutes,minutes)}))};
}
