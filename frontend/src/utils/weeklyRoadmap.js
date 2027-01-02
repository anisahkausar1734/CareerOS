import {practiceTask,terms,skillKey} from "./skillDevelopment.js";
import {learningResourcePath} from "./learningLibrary.js";

// These are deliberately small practice scopes, not estimates of learning a
// whole technology or predictions of mastery. The server owns the current plan
// and milestone identities. No new completions or dates are persisted here.
const details={
 foundation:{label:"1 · Foundations",minutes:90,criterion:"Run a small working example, check a normal and an edge case, and explain a mistake you fixed."},
 specialization:{label:"2 · Specialization",minutes:120,criterion:"Apply the topic in a small working task, test the result, and document one limitation."},
 project:{label:"3 · Apply your skills",minutes:240,criterion:"Implement a tiny usable version of a role-relevant project with sample input/output, a test and a short README. A larger project can continue beyond this estimate."},
 review:{label:"4 · Review and demonstrate",minutes:60,criterion:"Reproduce one result or bug fix without relying on generated answers, explain your decisions, and review whether your recorded skills are accurate."}
};
export function validRoadmap(plan){
 if(!plan||!["READY","PROFILE_REQUIRED","ROLE_REQUIRED","SKILLS_REQUIRED","UNSUPPORTED_ROLE"].includes(plan.status)||!Array.isArray(plan.supportedRoles)||!Array.isArray(plan.milestones))return false;
 if(plan.status!=="READY")return true;
 return typeof plan.targetRole==="string"&&!!plan.targetRole.trim()&&typeof plan.planToken==="string"&&!!plan.planToken&&plan.milestones.length>0&&new Set(plan.milestones.map(s=>s?.id)).size===plan.milestones.length&&plan.milestones.every(s=>typeof s?.id==="string"&&!!s.id&&typeof s.title==="string"&&!!s.title.trim()&&typeof s.description==="string"&&Object.hasOwn(details,s.category)&&typeof s.completed==="boolean");
}
export function milestoneDetails(step){
 const d=details[step?.category];
 if(!d)return null;
 const skill=step.title.replace(/^Practice\s+/i,"");
 const activity=step.category==="foundation"||step.category==="specialization"?practiceTask(skill):step.category==="project"?"Choose one small role-relevant problem. Define a minimum working example with fictional data; build, test and document that version before expanding it.":"Choose one completed task, rebuild or explain part of it independently, reproduce a bug fix and record one improvement.";
 return {...d,activity,resourcePath:learningResourcePath(step.title)};
}
export function groupMilestones(steps){
 // The service returns a prerequisite-consistent order. Group contiguous
 // stages without sorting or dropping/recreating persisted IDs.
 const groups=[];
 for(const step of steps){
  const d=milestoneDetails(step);if(!d)continue;
  if(groups.at(-1)?.category!==step.category)groups.push({category:step.category,label:d.label,steps:[]});
  groups.at(-1).steps.push(step);
 }
 return groups;
}
export function weeklyFocus(steps,weeklyHours){
 const pending=steps.filter(s=>!s.completed);
 const known=Number.isInteger(weeklyHours)&&weeklyHours>=0&&weeklyHours<=40;
 const budget=known?weeklyHours*60:25;
 if(!pending.length)return {status:"COMPLETE",budget:known?budget:null,allocated:0,items:[]};
 if(known&&budget===0)return {status:"PAUSED",budget:0,allocated:0,items:[]};
 let remaining=budget;
 const items=[];
 for(const step of pending){
  if(remaining<=0)break;
  const estimate=milestoneDetails(step)?.minutes;
  if(!estimate)break;
  const minutes=Math.min(estimate,remaining);
  items.push({step,minutes,estimate,partial:minutes<estimate});
  remaining-=minutes;
  // Never suggest starting a later step if an earlier step only fits partly.
  if(minutes<estimate||!known)break;
 }
 return {status:known?"PLANNED":"STARTER",budget:known?budget:null,allocated:budget-remaining,items};
}
// Rolling estimate, not calendar scheduling or tracked hours. A milestone is
// allocated at most once in the list, even if its practice crosses several weeks.
export function fourWeekFocus(steps,weeklyHours){
 const first=weeklyFocus(steps,weeklyHours);
 const budget=first.budget===null?null:first.budget*4;
 if(first.status!=="PLANNED")return {status:first.status,budget,allocated:0,items:[],weeks:[]};
 const perWeek=first.budget,weeks=Array.from({length:4},(_,i)=>({week:i+1,allocated:0,budget:perWeek}));
 const items=[];
 let weekIndex=0,allocated=0;
 for(const step of steps.filter(s=>!s.completed)){
  if(weekIndex>=4)break;
  const estimate=milestoneDetails(step)?.minutes;
  if(!estimate)break;
  let remaining=estimate;
  const slices=[];
  while(remaining>0&&weekIndex<4){
   const week=weeks[weekIndex],available=perWeek-week.allocated;
   if(available<=0){weekIndex++;continue}
   const minutes=Math.min(available,remaining);
   slices.push({week:week.week,minutes});week.allocated+=minutes;allocated+=minutes;remaining-=minutes;
   if(week.allocated===perWeek)weekIndex++;
  }
  if(slices.length)items.push({step,estimate,minutes:estimate-remaining,partial:remaining>0,slices});
  if(remaining>0)break;
 }
 return {status:first.status,budget,allocated,items,weeks};
}

// Narrow, local project scopes derived from the reviewed role catalogue. These
// skills are study topics, not automatically inferred abilities or requirements
// for a real employer. The existing roadmap determines practice progress.
const projectIdeas={
 "Backend Engineer":["Study-task CRUD API",["SQL","REST APIs","Testing","Authentication & authorization"],"Use a local database and fictional tasks. Build create/list/update/delete, validate input and test two fictional accounts cannot access each other's tasks."],
 "Frontend Engineer":["Accessible study dashboard",["HTML","CSS","JavaScript","Responsive design","Accessibility","Testing"],"Build a responsive dashboard with fictional tasks, loading/empty/error states, keyboard navigation and one interaction test."],
 "Full-stack Engineer":["Responsive study tracker",["HTML","CSS","JavaScript","REST APIs","SQL","Authentication & authorization","Testing"],"Build a tiny local tracker with a responsive view, validated API and fictional accounts. Test ownership and one edge case."],
 "Software Engineer":["Command-line study task organizer",["DSA","OOP","Git","Testing"],"Use fictional tasks, implement add/search/sort, test empty and duplicate inputs, and explain the data structure and complexity."],
 "AI/ML Engineer":["Small classifier comparison",["Python","Statistics","Data preprocessing","Machine learning","Model evaluation"],"Use synthetic data; reproduce a baseline and a simple classifier, report held-out precision/recall and explain one limitation."],
 "Data Scientist":["Reproducible exploratory notebook",["Statistics","Data preprocessing","Data visualization","Machine learning","Model evaluation","Reproducibility"],"Summarize a fictional dataset, visualize uncertainty and compare a baseline on held-out data. Repeat from saved notebook instructions."],
 "Data Analyst":["Fictional business metrics dashboard",["SQL","Spreadsheets","Statistics","Data preprocessing","Data visualization"],"Clean a tiny synthetic sales dataset, write queries and present two clearly defined metrics. Verify totals and explain limitations."],
 "Data Engineer":["Local batch data pipeline",["Python","SQL","Data modeling","Data pipelines","Data quality"],"Load fictional records, validate schema, handle duplicates and rerun safely. Document reproducible inputs and failure handling."],
 "DevOps Engineer":["Local service delivery pipeline",["Linux","Git","Automation scripting","Docker","CI/CD"],"Containerize a tiny local service, run a test script and document success/failure and rollback. No cloud deployment or paid runner required."],
 "Cybersecurity Engineer":["Toy application defensive review",["Security fundamentals","Authentication & authorization","Threat modeling","Web security"],"Draw the data flow of your own toy local application, use synthetic accounts to verify access boundaries, and document defensive fixes and safe logging."],
 "Mobile Engineer":["Offline study checklist",["Mobile UI","REST APIs","Testing","Accessibility","Mobile persistence"],"Build a tiny local mobile checklist with synthetic records, handle offline/empty/invalid states and test a small-screen interaction."]
};
export function roadmapProjects(plan){
 if(plan?.status!=="READY"||!Object.hasOwn(projectIdeas,plan.targetRole))return [];
 const [title,skills,task]=projectIdeas[plan.targetRole];
 const learning=plan.milestones.filter(s=>s.category==="foundation"||s.category==="specialization");
 const keys=new Set(skills.map(skillKey));
 const relevant=learning.filter(s=>keys.has(skillKey(s.title.replace(/^Practice\s+/i,""))));
 const pending=relevant.filter(s=>!s.completed);
 const remainingLearning=learning.filter(s=>!s.completed);
 const project=plan.milestones.find(s=>s.category==="project");
 if(!project)return [];
 return [{title,skills,task,criterion:"Save a reproducible example, test one normal and one edge case, and write a short README explaining decisions, actual results and limitations.",pending:pending.map(s=>s.title),remainingLearning:remainingLearning.length,checked:project.completed,path:"/projects"}];
}
export function roadmapOverview(plan,profile){
 const steps=plan.milestones;
 return {declared:profile&&Array.isArray(profile.skills)?terms(profile.skills):null,foundations:steps.filter(s=>s.category==="foundation"),specializations:steps.filter(s=>s.category==="specialization"),checked:steps.filter(s=>s.completed).length,total:steps.length,phase:steps.find(s=>!s.completed)?.category||null};
}
export function effortLabel(minutes){
 const h=Math.floor(minutes/60),m=minutes%60;
 return [h?h+"h":"",m?m+"m":""].filter(Boolean).join(" ")||"0m";
}
export function roadmapYearNote(profile){
 switch(profile?.currentYear){
 case "1st Year":return "Give foundations and small experiments room. You do not need a portfolio milestone or final career decision immediately.";
 case "2nd Year":return "Build on foundations, then aim for one manageable project you can explain independently.";
 case "3rd Year":return "Alongside the ordered skills, keep one small tested project and its resume evidence useful for internship exploration.";
 case "4th Year":return "Your academic timeline may be shorter. Keep prerequisites in order, but make the essential practice visible in a small project and prepare applications and interviews alongside learning when you can.";
 default:return "Follow the prerequisite order at your pace; no academic-year deadline is assumed.";
 }
}
