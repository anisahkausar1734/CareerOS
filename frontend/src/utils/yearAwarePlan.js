const stages={"1st Year":"Explore foundations","2nd Year":"Build core skills","3rd Year":"Build career evidence","4th Year":"Prepare for applications"};
const action=(id,title,reason,path,minutes)=>({id,title,reason,path,minutes});
export function yearAwarePlan(profile,evidence={},options={}){
 if(!profile)return null;
 const year=Object.hasOwn(stages,profile.currentYear)?profile.currentYear:"Unknown";
 const exploring=profile.exploring===true||!profile.dreamRole?.trim();
 const hours=Number.isInteger(profile.weeklyHours)&&profile.weeklyHours>=0&&profile.weeklyHours<=40?profile.weeklyHours:null;
 const roadmap=evidence.roadmap,projects=evidence.projects,applications=evidence.applications,resume=evidence.resume;
 const hasSkills=Array.isArray(profile.skills)&&profile.skills.some(s=>typeof s==="string"&&s.trim());
 const late=year==="3rd Year"||year==="4th Year";
 const tasks=[];
 const interest=Array.isArray(profile.interests)?profile.interests.find(x=>typeof x==="string"&&x.trim()):null;
 const add=(...args)=>{if(!tasks.some(t=>t.id===args[0]))tasks.push(action(...args))};
 const learn=()=>add("learn","Practice one learning topic","Choose a small exercise, try it without copying a solution, then explain it in your own words.","/resources",45);
 const compare=()=>add("compare","Compare two career directions",interest?"Start with your interest in "+interest+": compare two roles and try their small starter tasks.":"Compare two roles in Career Roadmap; try a small task and note what you enjoy.","/roadmap?view=explore",30);
 const profileAction=()=>add("profile","Update your starting point","Record what you actually know, a target if you have one, and available study time.","/profile/edit",10);
 const project=()=>add("project",Array.isArray(projects)&&projects.length?"Strengthen one project":"Plan a small portfolio project",Array.isArray(projects)&&projects.length?"Choose a project and document one improvement with evidence.":"Pick one problem you care about; write a small scope and record it privately.","/projects",45);
 const cv=()=>add("resume",options.hosted?"Draft or refine a fictional résumé":profile.hasResume?"Review your résumé":"Create a first résumé draft",options.hosted?"Draft privately in the browser without uploading a PDF.":profile.hasResume?(resume?.status==="READY"?"Use the document checklist to improve one concrete bullet.":"Review the private document and check what the text extraction can assess."):"Record skills and projects honestly; uploading a PDF is optional.",options.hosted||!profile.hasResume?"/resume-refinement":"/resume-center",30);
 const prep=()=>add("prep",roadmap?.status==="UNSUPPORTED_ROLE"?"Review available interview practice":"Practice one interview question",roadmap?.status==="UNSUPPORTED_ROLE"?"Your saved goal has no reviewed role checklist here. Browse supported practice topics or prepare general questions relevant to your own field.":"Try a role-specific question aloud before revealing the hint or answer checkpoints.","/interview-prep",30);
 const opportunity=()=>add("opportunity",Array.isArray(applications)&&applications.length?"Review your applications":options.hosted?"Practice opportunity tracking":"Explore relevant openings",Array.isArray(applications)&&applications.length?"Review your own tracker and choose a follow-up or next application.":options.hosted?"Record a fictional opportunity and practice managing its status. No live search or application is made.":"Look at requirements for one listing. Searching is manual and applying is your decision.",options.hosted||Array.isArray(applications)&&applications.length?"/application-tracker":year==="4th Year"?"/jobs":"/internships",30);
 const gap=()=>add("gap","Review your role skill gaps","Compare your declared skills with the local role checklist, not a hiring score.","/skill-gap",20);
 const advance=()=>add("roadmap","Work on the next roadmap milestone","Your current role plan has self-reported milestones remaining. Do a small practice task before marking it complete.","/roadmap",45);
 // A deliberate request selects the same existing action factories as the default plan.
 // Do not create a parallel score, role inference or separate learning engine.
 const roleUnavailable=exploring||roadmap?.status==="UNSUPPORTED_ROLE";
 const preferred={
  compare,
  profile:profileAction,
  learn:()=>roleUnavailable?compare():learn(),
  project,
  resume:cv,
  prep,
  opportunity,
  gap:()=>roleUnavailable?compare():gap(),
  roadmap:()=>roleUnavailable?compare():roadmap?.status==="READY"&&roadmap.completedCount<roadmap.milestones?.length?advance():roadmap?.status==="READY"?learn():gap()
 };
 if(Object.hasOwn(preferred,options.priority))preferred[options.priority]();
 if(exploring){
   compare(); if(!hasSkills)profileAction();
   if(late){project();if(year==="4th Year")prep();else cv();}else{if(year==="2nd Year")project();profileAction();project();}
 }else{
   if(!hasSkills)profileAction();
   if(year==="4th Year"){
     // In the closed pilot, a role milestone is actionable while uploaded résumé completion is intentionally unavailable.
     if(options.hosted){if(roadmap?.status==="READY"&&roadmap.completedCount<roadmap.milestones?.length)advance();else if(roadmap?.status==="UNSUPPORTED_ROLE")compare();else if(roadmap?.status!=="READY")gap();}
     if(!profile.hasResume)cv();opportunity();prep();
   }
   if(year==="3rd Year"){if(Array.isArray(projects)&&!projects.length)project();if(!profile.hasResume)cv();}
   if(roadmap?.status==="READY"&&roadmap.completedCount<roadmap.milestones?.length)advance();
   else if(roadmap?.status==="READY"){project();learn();}
   else if(roadmap?.status==="UNSUPPORTED_ROLE"){compare();profileAction();}
   else gap();
   if(year==="3rd Year"){project();opportunity();cv();}
   if(year==="1st Year"){learn();project();}else if(year==="2nd Year"||year==="Unknown"){project();learn();}
   cv();prep();
 }
 // Availability establishes a suggested time budget, never a restriction.
 const selected=tasks.slice(0,3);
 const budget=hours===null?null:hours*60;
 const minutes=budget===null?null:Math.floor(budget/Math.max(1,selected.length)/5)*5;
 return {year,stage:stages[year]||"Choose your starting point",goal:exploring?"Still exploring":profile.dreamRole,exploring,hours,
 actions:selected.map(t=>({...t,minutes:minutes===null?t.minutes:Math.min(t.minutes,minutes)}))};
}
