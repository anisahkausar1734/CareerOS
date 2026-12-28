import {journeyTextError} from "./journeyInputs.js";
import {yearAwarePlan} from "./yearAwarePlan.js";
import {nextGoal,nextGoalLabel} from "./nextGoals.js";

export const SITUATION_LIMIT=500;
export const situationPrompts=Object.freeze([
 {id:"compare",label:"Help me find my direction"},
 {id:"gap",label:"What should I learn?"},
 {id:"project",label:"I want to build or show projects"},
 {id:"resume",label:"I need a resume"},
 {id:"opportunity",label:"I'm looking for opportunities"},
 {id:"prep",label:"I have an interview coming up"},
 {id:"study",label:"I’m considering higher studies"}
]);
const rules=[
 ["compare",/\b(explor\w*|confused|undecided|not sure|don't know|do not know|which career|which role|different fields)\b/i],
 ["profile",/\b(update (my )?profile|change (my )?goal|change (my )?role|add (my )?skills|update (my )?skills)\b/i],
 ["gap",/\b(skill gaps?|what (?:skills|should i learn)|learn|learning|study|course|where (?:do i|to) start|beginner|new to|no skills|starting from scratch)\b/i],
 ["roadmap",/\b(roadmap|learning plan|study plan|milestones?)\b/i],
 ["project",/\b(projects?|portfolio|hackathons?|github|show my work)\b/i],
 ["resume",/(?:\br[eé]sum[eé](?!\w)|\b(?:cv|ats|cover letter)\b)/i],
 ["opportunity",/\b(internships?|job(?:s| search)?|placements?|applications?|opportunit(?:y|ies)|apply|applied)\b/i],
 ["study",/\b(higher studies|postgraduate|masters?|research degree|graduate school|m\.?tech|phd)\b/i],
 ["prep",/\b(interviews?|mock interviews?|technical round|interview prep|interview practice)\b/i]
];
const byId=new Set(rules.map(([id])=>id));
const useSaved=/^(use (my )?(saved )?plan|next step|what (?:should|can) i do next\??|what next\??)$/i;
export function guidanceForSituation(profile,evidence={},options={},input="",explicit=null){
 const text=typeof input==="string"?input.trim():"";
 const issue=journeyTextError(input,{label:"Situation",max:SITUATION_LIMIT,multiline:true});
 if(issue)return {kind:"clarify",message:issue};
 if(!profile)return {kind:"setup",message:options.profileUnavailable?"Your profile could not load. Refresh before personalised recommendations.":"Start with a few optional profile preferences; no resume or chosen role required.",actions:[{id:"profile",title:options.profileUnavailable?"Review your profile":"Set up your profile",path:options.profileUnavailable?"/profile/edit":"/profile-setup",reason:"CareerOS uses your own starting point."}]};
 if(profile.weeklyHours===0||/\b(no (?:study )?time|zero hours|0 hours|taking a break|need a break)\b/i.test(text)){
   return {kind:"pause",message:"It's okay to pause. No tasks are scheduled; your records stay as they are. Revisit your plan when you're ready.",actions:[{id:"profile",title:"Adjust your availability when ready",path:"/profile/edit",reason:"Your weekly time is optional, not a requirement.",minutes:0}]};
 }
 let priority=byId.has(explicit)?explicit:null;
 if(!priority&&explicit!=="saved"){
   if(!text||useSaved.test(text)){if(!text)return {kind:"clarify",message:"Describe what you want help with, choose an optional topic, or use your saved plan."};}
   else{
     const matches=rules.filter(([,pattern])=>pattern.test(text)).map(([id])=>id);
     const interestOnly=(profile.exploring||!profile.dreamRole)&&!matches.length&&/\b(interested in|interest in|i like|i enjoy|curious about|want to explore)\b/i.test(text);
     if(interestOnly)matches.push("compare");
     if((profile.exploring||!profile.dreamRole)&&matches.length>1&&matches.every(id=>["compare","gap","roadmap"].includes(id)))priority="compare";
     else if(matches.length!==1)return {kind:"clarify",message:matches.length?"There are a few possible priorities here. Which one would help you most right now?":"I’m not sure which step fits your situation. Choose a topic below or use the plan from your profile.",choices:situationPrompts};
     else priority=matches[0];
   }
 }
 const plan=yearAwarePlan(profile,evidence,{hosted:options.hosted,priority,calendarYear:options.calendarYear});
 const unsupported=evidence.roadmap?.status==="UNSUPPORTED_ROLE"||evidence.skillGap?.analysisStatus==="UNSUPPORTED_ROLE";
 const notes=[plan.timing.reason,plan.timing.graduation,plan.timing.availability];
 if(plan.exploring&&!unsupported)notes.push("Reviewed role comparisons currently cover technical pathways; your other career interests can remain open.");
 if(unsupported)notes.push("CareerOS does not currently have a reviewed role checklist for your saved goal. You can keep your goal and use general projects, resume and tracking features; the comparison view covers reviewed technical roles only.");
 if(evidence.skillGap?.analysisStatus==="SKILLS_REQUIRED"&&plan.actions[0]?.id!=="gap"&&!plan.exploring)notes.push("No practiced skills are recorded yet, so Skill Gap has not been assessed. Continue using actual checked roadmap progress when available; this is not a completed skills report.");
 if(!Array.isArray(evidence.projects)||!Array.isArray(evidence.applications)||!evidence.roadmap||!evidence.skillGap)notes.push("Some saved evidence is unavailable; suggestions use only available records.");
 if(text&&priority)notes.push("Your description selected a topic, not verified facts. The recommendation uses saved profile and records; your description is not saved.");
 return {kind:"recommendation",message:plan.actions[0]?.reason||"Choose a small next action.",actions:plan.actions,notes};
}


const promptsByGoal={
 LEARN_SKILLS:[["gap","Review what to learn"],["roadmap","Work on a learning milestone"],["project","Build a practice project"]],
 BUILD_PROJECTS:[["project","Plan or document a project"],["gap","Identify useful skills"],["resume","Describe my work on a resume"]],
 FIND_INTERNSHIP:[["opportunity","Find or track opportunities"],["resume","Prepare my resume"],["project","Show evidence of my projects"]],
 PREPARE_PLACEMENTS:[["prep","Practice interviews"],["resume","Improve my resume"],["opportunity","Organize applications"]],
 HIGHER_STUDIES:[["study","Clarify subjects and research interests"],["project","Document an academic project"],["resume","Draft an academic resume"]]
};
export function profileSummary(profile,evidence={}){
 if(!profile)return [];
 const skills=Array.isArray(profile.skills)?profile.skills.filter(s=>typeof s==="string"&&s.trim()):[];
 return [
  ["Year",profile.currentYear&&profile.currentYear!=="Unknown"?profile.currentYear:"Not specified"],
  ["Branch",profile.branch?.trim()||"Not specified"],
  ["Expected graduation",Number.isInteger(profile.graduationYear)?String(profile.graduationYear):"Not specified"],
  ["Direction",profile.exploring||!profile.dreamRole?"Finding my direction":profile.dreamRole],
  ["Next goal",nextGoalLabel(profile.nextGoal)],
  ["Skills practiced",skills.length?skills.slice(0,6).join(", ")+(skills.length>6?" + "+(skills.length-6)+" more":""):"Not recorded"],
  ["Time",Number.isInteger(profile.weeklyHours)?profile.weeklyHours+" hours/week":"Flexible / not specified"],
  ["Work recorded",Array.isArray(evidence.projects)?evidence.projects.length+" private project"+(evidence.projects.length===1?"":"s"):"Projects not loaded"],
  ["Resume",profile.hasResume?"Document recorded":"Optional / not recorded"]
 ];
}
export function personalQuestion(profile,evidence={}){
 const goal=nextGoal(profile?.nextGoal);
 const exploring=profile?.exploring!==false||!profile?.dreamRole;
 const unsupported=evidence.roadmap?.status==="UNSUPPORTED_ROLE"||evidence.skillGap?.analysisStatus==="UNSUPPORTED_ROLE";
 if(exploring)return {text:"What would help you find your direction right now?",interestHint:"If there is a skill or field you are curious about, you can mention it in your own words (optional).",choices:[{id:"compare",label:"Browse career directions"},{id:"gap",label:"Find a starting point for learning"},{id:"project",label:"Try a small project"},{id:"study",label:"Think about higher studies"}]};
 const goalPrompts=promptsByGoal[goal?.id];
 if(unsupported)return {text:"Your goal is outside the reviewed role catalogue. What would help right now?",choices:[{id:"compare",label:"Browse reviewed career directions"},{id:"project",label:"Document a project"},{id:"resume",label:"Prepare a resume"},{id:"study",label:"Think about higher studies"}]};
 const next=yearAwarePlan(profile,evidence)?.actions?.[0]?.id;
 const firstLabel=next==="gap"?"Start with Skill Gap Analysis":next==="roadmap"?"Continue with Career Roadmap":"Practise with Learning Resources";
 const choices=[{id:"saved",label:firstLabel},...(goalPrompts?goalPrompts.map(([id,label])=>({id,label})):situationPrompts)];
 const intro=goal?.id==="HIGHER_STUDIES"?"You’re considering higher studies.":goalPrompts?"You’re hoping to "+goal.label.toLowerCase()+".":"You have a career direction in mind.";
 const sequencePrompt=next==="gap"?" Let's start with Skill Gap Analysis to see what's missing and the learning order.":next==="roadmap"?" The Roadmap is the next suggested step based on your current saved evidence.":" Your current roadmap milestones are checked; practise at your own pace with Learning Resources.";
 return {text:intro+sequencePrompt+" What would help most right now?",choices};
}
