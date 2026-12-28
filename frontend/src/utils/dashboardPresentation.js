import {resumePresence} from "./yearAwarePlan.js";
// Labels report actual available evidence. No invented stage-completion scores.
const count=(a,singular,plural=singular+"s")=>Array.isArray(a)?a.length+" "+(a.length===1?singular:plural):"Not loaded";
export function dashboardJourney(profile,plan,evidence={},options={}){
 const next=plan?.actions?.[0];
 const action=next?.id;
 const destination=(ids,defaultPath)=>ids.includes(action)?next.path:defaultPath;
 const active=(ids)=>ids.includes(action);
 const {roadmap,projects,applications,resume}=evidence;
 const resumeState=resumePresence(resume);
 const hasRoadmap=roadmap?.status==="READY"&&Array.isArray(roadmap.milestones);
 const checked=hasRoadmap?roadmap.completedCount:null;
 const total=hasRoadmap?roadmap.milestones.length:null;
 return [
  {title:"Explore & Discover",description:"Compare directions and clarify what interests you.",status:!profile?"Set up your profile":plan?.exploring?"Finding my direction":"Goal selected",path:destination(["compare",...(plan?.exploring?["profile"]:[])],"/career-explorer"),suggested:active(["compare"])||(!!plan?.exploring&&active(["profile"])),tone:"purple"},
  {title:"Plan Your Path",description:"Understand role skill gaps and shape your roadmap.",status:plan?.exploring?"Choose a role when ready":hasRoadmap?"Role plan available":roadmap?"Review your role & skills":"Not loaded",path:destination(["gap","profile","study"],plan?.exploring?"/roadmap":"/skill-gap"),suggested:active(["gap","study"])||(!plan?.exploring&&active(["profile"])),tone:"green"},
  {title:"Learn & Build",description:"Practice core skills and create useful projects.",status:hasRoadmap?checked+" / "+total+" checked":count(projects,"project"),path:destination(["roadmap","learn","project"],plan?.exploring?"/projects":"/roadmap"),suggested:active(["roadmap","learn","project"]),tone:"blue"},
  {title:"Prepare & Optimize",description:"Refine your resume and practise interviews.",status:options.hosted?"Fictional draft available":resumeState==="PRESENT"?(resume?.status==="READY"?"Resume review available":"Current PDF saved"):resumeState==="ABSENT"?"No current PDF":"Resume not assessed",path:destination(["resume","prep"],options.hosted||resumeState==="ABSENT"?"/resume-center?view=builder":"/resume-center"),suggested:active(["resume","prep"]),tone:"amber"},
  {title:"Find Opportunities",description:"Find roles, review requirements and track applications.",status:count(applications,"tracked opportunity","tracked opportunities"),path:destination(["opportunity"],options.hosted?"/application-tracker":plan?.year==="4th Year"?"/jobs":"/internships"),suggested:active(["opportunity"]),tone:"purple"},
  {title:"Grow & Advance",description:"Reflect on progress, evidence and your next goal.",status:Array.isArray(projects)?count(projects.filter(p=>p.status==="COMPLETED"),"completed project"):"Not loaded",path:"/copilot?tab=insights",suggested:false,tone:"teal"}
 ];
}
