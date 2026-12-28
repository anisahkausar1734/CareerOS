import {INTERNSHIP_ANALYZE_PATH} from "./opportunityRoutes.js";
import {RESUME_ATS_PATH} from "./atsReview.js";
import {questionInputError} from "./journeyInputs.js";
import {safeCopilotLink} from "./copilot.js";
export const MENTOR_ENDPOINT="/api/copilot/me";
export const mentorSuggestions=Object.freeze([
 "🎯 How to improve ATS checklist",
 "📄 Review My Resume",
 "💼 Internship Tips",
 "🎤 Speaking Skills",
 "🚀 Projects to build",
 "🧠 Skill Gap Analysis"
]);
const choices=[
 {question:"How can I improve my resume ATS checklist?",extra:{label:"Resume Center · ATS check",path:RESUME_ATS_PATH}},
 {question:"Review my resume."},
 {question:"How should I track internship applications?",extra:{label:"Analyze an opportunity",path:INTERNSHIP_ANALYZE_PATH}},
 {question:"Practice interview questions",speaking:true},
 {question:"What projects should I build for my current role?"},
 {question:"What skills should I learn next?"}
];
export function mentorRequest(prompt){
 if(questionInputError(prompt))return null;
 const input=prompt.trim();
 const plain=s=>s.replace(/^[^\p{L}\p{N}]+/u,"").trim().toLowerCase();
 if(plain(input)==="how to improve ats score")return choices[0]; // legacy wording; no actual ATS score
 const index=mentorSuggestions.findIndex(s=>plain(s)===plain(input));
 if(index>=0)return choices[index];
 if(/\b(?:speaking skills|communication skills|public speaking|self[- ]introduction)\b/i.test(input))return choices[3];
 return {question:input};
}
export function mentorMessage(data,request){
 if(typeof data?.response!=="string")return null;
 const links=Array.isArray(data.links)?data.links.filter(safeCopilotLink):[];
 if(request?.extra&&data.supported===true&&[choices[0].extra,choices[2].extra].some(x=>x===request.extra))links.push(request.extra);
 if(data.supported===true&&(request?.speaking||data.topic==="INTERVIEW_PREP"))links.push({label:"Interview Prep",path:"/interview-prep"});
 const exercise=request?.speaking&&data.supported===true?"Speaking practice (optional, general exercise):\n1. Explain one real project in 60 seconds: problem, your contribution, implementation, and a tested result or limitation.\n2. Practice the same explanation slowly aloud; pause before answering a follow-up. Record yourself privately if useful, but do not upload a recording here.\n3. Check clarity, filler words and whether your evidence supports each claim. Repeat with one technical trade-off. CareerOS does not grade speaking ability.":"";
 return {sender:"mentor",text:data.response,evidence:Array.isArray(data.evidence)?data.evidence:[],links,exercise,supported:data.supported};
}
