export const copilotSuggestions=Object.freeze([
 "Why am I not getting interviews?",
 "What skills should I learn next?",
 "How can I reach my dream company?",
 "How strong is my profile?",
 "What projects should I build?"
]);
const paths=new Set(["/skill-gap","/resume-center","/career-roadmap","/roadmap","/resources","/application-tracker","/internships","/internships?mode=analyze","/jobs","/projects","/project-intelligence","/profile/edit","/career-explorer"]);
export function safeCopilotLink(link){return typeof link?.label==="string"&&paths.has(link?.path);}
export function copilotError(error){
 const status=error?.response?.status;
 if(status===401||status===403)return "Please sign in again or refresh your session before asking.";
 if(status===400)return "Use a question of 1–500 characters.";
 return "Local guidance is unavailable. Check your backend or try again. No answer was invented.";
}
