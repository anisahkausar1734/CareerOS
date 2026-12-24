import {yearAwarePlan} from "./yearAwarePlan.js";

export const SITUATION_LIMIT=500;
export const situationPrompts=Object.freeze([
 {id:"compare",label:"I'm still exploring"},
 {id:"gap",label:"What should I learn?"},
 {id:"project",label:"I want to build or show projects"},
 {id:"resume",label:"I need a résumé"},
 {id:"opportunity",label:"I'm looking for opportunities"},
 {id:"prep",label:"I have an interview coming up"}
]);
const rules=[
 ["compare",/\b(explor\w*|confused|undecided|not sure|don't know|do not know|which career|which role|different fields)\b/i],
 ["profile",/\b(update (my )?profile|change (my )?goal|change (my )?role|add (my )?skills|update (my )?skills)\b/i],
 ["gap",/\b(skill gaps?|what (?:skills|should i learn)|learn|learning|study|course|where (?:do i|to) start|beginner|new to)\b/i],
 ["roadmap",/\b(roadmap|learning plan|study plan|milestones?)\b/i],
 ["project",/\b(projects?|portfolio|hackathons?|github|show my work)\b/i],
 ["resume",/(?:\br[eé]sum[eé](?!\w)|\b(?:cv|ats|cover letter)\b)/i],
 ["opportunity",/\b(internships?|job(?:s| search)?|placements?|applications?|opportunit(?:y|ies)|apply|applied)\b/i],
 ["prep",/\b(interviews?|mock interviews?|technical round|interview prep|interview practice)\b/i]
];
const byId=new Set(rules.map(([id])=>id));
const useSaved=/^(use (my )?(saved )?plan|next step|what (?:should|can) i do next\??|what next\??)$/i;
export function guidanceForSituation(profile,evidence={},options={},input="",explicit=null){
 const text=typeof input==="string"?input.trim():"";
 if(text.length>SITUATION_LIMIT)return {kind:"clarify",message:"Keep the situation to 500 characters or fewer."};
 if(!profile)return {kind:"setup",message:options.profileUnavailable?"Your profile could not load. Refresh before personalised recommendations.":"Start with a few optional profile preferences; no résumé or chosen role required.",actions:[{id:"profile",title:options.profileUnavailable?"Review your profile":"Set up your profile",path:options.profileUnavailable?"/profile/edit":"/profile-setup",reason:"CareerOS uses your own starting point."}]};
 if(profile.weeklyHours===0||/\b(no (?:study )?time|zero hours|0 hours|taking a break|need a break)\b/i.test(text)){
   return {kind:"pause",message:"It's okay to pause. No tasks are scheduled; your records stay as they are. Revisit your plan when you're ready.",actions:[{id:"profile",title:"Adjust your availability when ready",path:"/profile/edit",reason:"Your weekly time is optional, not a requirement.",minutes:0}]};
 }
 let priority=byId.has(explicit)?explicit:null;
 if(!priority&&explicit!=="saved"){
   if(!text||useSaved.test(text)){if(!text)return {kind:"clarify",message:"Describe what you want help with, choose an optional topic, or use your saved plan."};}
   else{
     const matches=rules.filter(([,pattern])=>pattern.test(text)).map(([id])=>id);
     if(matches.length!==1)return {kind:"clarify",message:matches.length?"There are a few possible priorities here. Which one would help you most right now?":"I’m not sure which step fits your situation. Choose a topic below or use the plan from your profile.",choices:situationPrompts};
     priority=matches[0];
   }
 }
 const plan=yearAwarePlan(profile,evidence,{hosted:options.hosted,priority});
 const unsupported=evidence.roadmap?.status==="UNSUPPORTED_ROLE";
 const notes=[];
 if(unsupported)notes.push("CareerOS does not currently have a reviewed role checklist for your saved goal. You can keep your goal and use general projects, résumé and tracking features; the comparison view covers reviewed technical roles only.");
 if(!Array.isArray(evidence.projects)||!Array.isArray(evidence.applications)||!evidence.roadmap)notes.push("Some saved evidence is unavailable; suggestions use only available records.");
 if(text&&priority)notes.push("Your description selected a topic, not verified facts. The recommendation uses saved profile and records; your description is not saved.");
 return {kind:"recommendation",message:plan.actions[0]?.reason||"Choose a small next action.",actions:plan.actions,notes};
}
