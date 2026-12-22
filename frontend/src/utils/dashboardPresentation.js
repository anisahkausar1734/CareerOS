// Labels report actual available evidence. No invented stage-completion scores.
const count=(a,singular,plural=singular+"s")=>Array.isArray(a)?a.length+" "+(a.length===1?singular:plural):"Not loaded";
export function dashboardJourney(profile,plan,evidence={}){
 const action=plan?.actions?.[0]?.id;
 const active=(ids)=>ids.includes(action);
 const {roadmap,projects,applications,resume}=evidence;
 const hasRoadmap=roadmap?.status==="READY"&&Array.isArray(roadmap.milestones);
 const checked=hasRoadmap?roadmap.completedCount:null;
 const total=hasRoadmap?roadmap.milestones.length:null;
 return [
  {title:"Explore & Discover",description:"Compare directions and clarify what interests you.",status:!profile?"Set up your profile":plan?.exploring?"Still exploring":"Goal selected",path:plan?.exploring?"/interview-prep":"/profile/edit",suggested:active(["compare"])||(!!plan?.exploring&&active(["profile"])),tone:"purple"},
  {title:"Plan Your Path",description:"Understand role skill gaps and shape your roadmap.",status:plan?.exploring?"Choose a role when ready":hasRoadmap?"Role plan available":roadmap?"Review your role & skills":"Not loaded",path:"/skill-gap",suggested:active(["gap"])||(!plan?.exploring&&active(["profile"])),tone:"green"},
  {title:"Learn & Build",description:"Practice core skills and create useful projects.",status:hasRoadmap?checked+" / "+total+" checked":count(projects,"project"),path:plan?.exploring?"/projects":"/roadmap",suggested:active(["roadmap","learn","project"]),tone:"blue"},
  {title:"Prepare & Optimize",description:"Refine your résumé and practise interviews.",status:resume?.status==="READY"?"Résumé reviewed":profile?.hasResume?"Résumé uploaded":"Résumé optional",path:"/resume-center",suggested:active(["resume","prep"]),tone:"amber"},
  {title:"Find Opportunities",description:"Find roles, review requirements and track applications.",status:count(applications,"tracked opportunity","tracked opportunities"),path:plan?.year==="4th Year"?"/jobs":"/internships",suggested:active(["opportunity"]),tone:"purple"},
  {title:"Grow & Advance",description:"Reflect on progress, evidence and your next goal.",status:Array.isArray(projects)?count(projects.filter(p=>p.status==="COMPLETED"),"completed project"):"Not loaded",path:"/copilot?tab=insights",suggested:false,tone:"teal"}
 ];
}
