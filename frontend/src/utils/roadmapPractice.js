import {milestoneDetails,roadmapProjects} from "./weeklyRoadmap.js";
import {skillKey} from "./skillDevelopment.js";

// Ordered small practice slices. These are suggested actions, not completed
// subskills. A final slice is the only control that saves the whole milestone.
const topicActions={
 sql:["SELECT and filtering","Joins on fictional tables","Empty-result and edge-case checks"],
 "relational databases":["Tables and relationships","Keys and a local example","Constraint and query checks"],
 git:["Repository and commit basics","Compare two commits","Undo safely and explain the result"],
 testing:["Expected results and normal cases","Boundary cases","Invalid input checks","Explain a failing test"],
 dsa:["Trace a small input","Implement list or search logic","Empty inputs and complexity"],
 html:["Semantic document structure","Accessible inputs and labels","Keyboard and markup checks"],
 css:["Box model and layout","Responsive rules","Narrow-screen checks"],
 javascript:["Values and functions","Event and input handling","Test invalid and empty values"],
 "rest apis":["Request and response design","Implement a local request","Validation and failure responses"],
 http:["Methods and status codes","Inspect a local request","Error and retry behavior"],
 "authentication & authorization":["Identity vs permissions","Toy account access boundary","Denied request tests","Explain the boundary"],
 python:["Values and functions","Implement a small local script","Test empty and invalid input"],
 java:["Types and methods","Implement a small local example","Test input edge cases"],
 "machine learning":["Baseline and data split","Train a small model","Compare results and limitations"],
 "model evaluation":["Held-out data and metrics","Evaluate a baseline","Compare errors","Explain metric limits"],
 statistics:["Summary and distribution","Compare fictional samples","Explain uncertainty"],
 "data preprocessing":["Inspect missing values","Transform synthetic records","Validate and document changes"],
 "data visualization":["Choose a chart and metric","Plot fictional values","Check scales and interpretation"],
 docker:["Image and container basics","Run a tiny local container","Check startup and failure"],
 networking:["Trace a toy connection","Identify protocol boundaries","Explain a local failure"],
 linux:["Files and permissions","Practise safe shell commands","Check a local failure"],
 accessibility:["Labels and semantic controls","Keyboard-only interaction","Review focus and errors","Document limitations"]
};
const stages={
 foundation:["Explore the fundamental concept","Implement a small working example","Test an edge case and explain"],
 specialization:["Review the prerequisite concept","Implement a minimal feature","Extend or integrate the example","Test and document limitations"],
 project:["Choose a small project scope","Define fictional inputs and outputs","Design the core structure","Build the first feature","Complete the working example","Test normal and edge cases","Review errors and limitations","Write a reproducible README"],
 review:["Reproduce a result independently","Explain decisions and one improvement"]
};
function actionsFor(step){
 const count=milestoneDetails(step).minutes/30;
 const key=skillKey(step.title.replace(/^Practice\s+/i,""));
 const candidate=Object.hasOwn(topicActions,key)?topicActions[key]:null;
 // Only use exact-length reviewed action sets; otherwise include the generic
 // application stages, each still anchored to the particular topic.
 if(!candidate)return stages[step.category];
 if(candidate.length>count)return [...candidate.slice(0,count-1),candidate.slice(count-1).join(" and ")];
 if(candidate.length<count)return [...candidate,"Document the reproducible example and limits"];
 return candidate;
}
function allocatePractice(plan,budget,{unfinishedOnly=false,localUnits=new Set(),pastUnits=new Set(),firstNumber=1}={}){
 const idea=roadmapProjects(plan)[0]||null,weeks=[];
 let week={number:firstNumber,minutes:0,items:[]};
 const finish=()=>{if(week.items.length)weeks.push(week);week={number:firstNumber+weeks.length,minutes:0,items:[]}};
 for(const step of plan.milestones){
  if(unfinishedOnly&&step.completed)continue;
  const actions=actionsFor(step),base=step.category==="project"&&idea?idea.title:step.title;
  // Stable units survive regrouping. Only the server can complete the final unit.
  const pending=actions.map((action,i)=>({action,key:step.id+":unit:"+i,index:i})).filter(unit=>!unfinishedOnly||unit.index===actions.length-1||!localUnits.has(unit.key));
  let cursor=0;
  while(cursor<pending.length){
   const available=Math.floor((budget-week.minutes)/30);
   if(available<1){finish();continue}
   const count=Math.min(available,pending.length-cursor),parts=pending.slice(cursor,cursor+count);
   cursor+=count;
   const final=parts.at(-1).index===actions.length-1,full=parts.length===actions.length;
   week.items.push({id:step.id+":"+parts.map(p=>p.index).join("-"),step,title:full?base:base+" — "+parts.map(p=>p.action).join(" + "),actions:parts.map(p=>p.action),unitKeys:parts.map(p=>p.key),minutes:count*30,final,carried:unfinishedOnly&&parts.some(p=>pastUnits.has(p.key)),idea:step.category==="project"?idea:null});
   week.minutes+=count*30;
  }
 }
 finish();
 return weeks;
}
export function practiceSchedule(plan,weeklyHours){
 if(plan?.status!=="READY")return {status:"UNAVAILABLE",budget:null,weeks:[]};
 const known=Number.isInteger(weeklyHours)&&weeklyHours>=0&&weeklyHours<=40;
 const budget=known?weeklyHours*60:null;
 if(known&&budget===0)return {status:"PAUSED",budget,weeks:[]};
 const idea=roadmapProjects(plan)[0]||null;
 const steps=plan.milestones;
 if(!known){
  return {status:"STARTER",budget:null,weeks:steps.map((step,i)=>{
   const title=step.category==="project"&&idea?idea.title:step.title;
   return {number:i+1,minutes:25,items:[{id:step.id+":starter",step,title,actions:[actionsFor(step)[0]],unitKeys:[],minutes:25,final:true,idea:step.category==="project"?idea:null}]};
  })};
 }
 // Initial allocation includes already checked milestones so marking a row
 // never shifts the visible week. Moving focus is an explicit separate action.
 return {status:"PLANNED",budget,weeks:allocatePractice(plan,budget)};
}
export function localPracticeChecked(item,units){
 return item.unitKeys?.length>0&&item.unitKeys.every(key=>units.has(key));
}
export function carryForwardSchedule(plan,schedule,activeIndex,localUnits){
 if(plan?.status!=="READY"||schedule.status!=="PLANNED"||!schedule.budget||!schedule.weeks[activeIndex])return null;
 const history=schedule.weeks.slice(0,activeIndex+1);
 const pastUnits=new Set(history.flatMap(w=>w.items.flatMap(item=>item.unitKeys||[])));
 const remaining=allocatePractice(plan,schedule.budget,{unfinishedOnly:true,localUnits,pastUnits,firstNumber:history.length+1});
 if(!remaining.length)return null;
 return {status:"PLANNED",budget:schedule.budget,weeks:[...history,...remaining],activeIndex:history.length};
}
export function reconcilePracticeSchedule(plan,schedule){
 const current=new Map(plan.milestones.map(step=>[step.id,step]));
 const idea=roadmapProjects(plan)[0]||null;
 return {...schedule,weeks:schedule.weeks.map(week=>({...week,items:week.items.filter(item=>current.has(item.step.id)).map(item=>({...item,step:current.get(item.step.id),idea:item.step.category==="project"?idea:null}))}))};
}
// Include selected week; deduplicate whole topics while retaining actions.
export function fourWeekTopics(schedule,index){
 const window=schedule.weeks.slice(index,index+4),topics=new Map();
 for(const week of window)for(const item of week.items){
  const key=item.step.id;
  if(!topics.has(key))topics.set(key,{id:key,title:item.idea?.title||item.step.title,actions:[],final:false,checked:item.step.completed});
  const topic=topics.get(key);
  topic.actions=[...new Set([...topic.actions,...item.actions])];
  topic.final=topic.final||item.final;
 }
 return {topics:[...topics.values()],hasReviewTime:window.reduce((sum,w)=>sum+w.minutes,0)<4*schedule.budget};
}
export function currentWeekIndex(schedule,requested){
 const n=typeof requested==="string"&&/^\d{1,4}$/.test(requested)?Number(requested):1;
 return Math.max(0,Math.min(schedule.weeks.length-1,n-1));
}
export function nextPendingWeek(schedule){
 const index=schedule.weeks.findIndex(w=>w.items.some(item=>!item.step.completed));
 return index===-1?null:index;
}
