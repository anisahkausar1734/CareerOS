import {copilotSuggestions,safeCopilotLink} from "./copilot.js";
import {mentorSuggestions,mentorRequest,mentorMessage,MENTOR_ENDPOINT} from "./mentor.js";
export const COPILOT_ENDPOINT=MENTOR_ENDPOINT;
export const COPILOT_TABS=Object.freeze(["insights","guidance"]);
export const COPILOT_INSIGHTS="/copilot?tab=insights";
export const COPILOT_GUIDANCE="/copilot?tab=guidance";
export function copilotTab(value){return COPILOT_TABS.includes(value)?value:"insights";}
export const guidanceSuggestions=Object.freeze([
 ...copilotSuggestions.map(prompt=>Object.freeze({prompt,label:prompt})),
 Object.freeze({label:"Improve my resume checklist",prompt:"How can I improve my resume checklist?",legacy:mentorSuggestions[0]}),
 Object.freeze({label:"Review my resume",prompt:"Review my resume.",legacy:mentorSuggestions[1]}),
 Object.freeze({label:"Internship tips",prompt:"How should I track internship applications?",legacy:mentorSuggestions[2]}),
 Object.freeze({label:"Practice speaking skills",prompt:"How can I practice speaking skills?",legacy:mentorSuggestions[3]}),
 Object.freeze({label:"Review my roadmap",prompt:"What is my roadmap?"})
]);
export function guidanceRequest(prompt){
 if(typeof prompt!=="string"||!prompt.trim()||prompt.length>500)return null;
 const entry=guidanceSuggestions.find(x=>x.prompt===prompt.trim());
 return mentorRequest(entry?.legacy||prompt);
}
const legacyRoutes=Object.freeze({
 "/career-intelligence":COPILOT_INSIGHTS,
 "/ai-mentor":COPILOT_GUIDANCE,
 "/mentor":COPILOT_GUIDANCE,
 "/copilot":COPILOT_GUIDANCE,
 "/career-roadmap":"/roadmap"
});
export function mapGuidanceLink(link){
 if(typeof link?.label!=="string"||typeof link.path!=="string")return null;
 const destination=Object.hasOwn(legacyRoutes,link.path)?legacyRoutes[link.path]:link.path;
 if(Object.hasOwn(legacyRoutes,link.path)||safeCopilotLink(link)||["/ats","/internship-analyzer","/interview-prep"].includes(destination))
   return {label:destination===COPILOT_INSIGHTS?"Copilot Insights":destination===COPILOT_GUIDANCE?"Career Copilot":link.label,path:destination};
 return null;
}
export function guidanceMessage(data,request){
 const message=mentorMessage(data,request);if(!message)return null;
 const links=new Map();
 // Keep existing mentor-added approved local exercises and all recognized backend links.
 for(const link of [...(Array.isArray(data.links)?data.links:[]),...message.links]){
   const mapped=mapGuidanceLink(link);if(mapped&&!links.has(mapped.path))links.set(mapped.path,mapped);
 }
 return {...message,sender:"copilot",links:[...links.values()]};
}
