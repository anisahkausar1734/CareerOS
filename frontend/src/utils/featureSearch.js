import {INTERNSHIP_ANALYZE_PATH} from "./opportunityRoutes.js";
import {RESUME_ATS_PATH} from "./atsReview.js";
import {journeyTextError} from "./journeyInputs.js";
// Reviewed, working internal student pages. Never navigate using arbitrary user input.
export const SEARCH_FEATURES=Object.freeze([
 ["Home","/dashboard","dashboard"],["My Profile","/profile","student profile"],["Edit Profile","/profile/edit","preferences student year"],["Career Progress","/progress","progress tracker milestones"],["Career Copilot","/copilot","guidance career intelligence insights career mentor coaching speaking"],["Career Explorer","/career-explorer","discover compare career paths engineering disciplines shortlist career direction"],["Skill Gap Analysis","/skill-gap","skills"],["Career Roadmap","/roadmap","learning plan"],["Learning Resources","/resources","study courses"],["Project Intelligence","/project-intelligence","private work portfolio projects github repository evidence"],["Resume Centre","/resume-center","resume center resume analysis CV PDF ATS preparation checklist job description"],["Resume Refinement","/resume-refinement","resume draft editing"],["Job Opportunities","/jobs","jobs job recommendations"],["Internship Opportunities","/internships","internships internship opportunities analyzer analyze analysis requirements eligibility"],["Application Tracker","/application-tracker","job applications"],["Interview & Placement Prep","/interview-prep","interview prep practice interview questions aptitude placement assessments"],["Notification Centre","/notifications","alerts reminders preferences notification inbox"],["Help & Feedback","/help-feedback","help FAQ bug report feedback support"],["Settings","/settings","account security password privacy theme notification language region"]
].map(([label,path,keywords])=>Object.freeze({label,path,keywords})));
export function searchFeatures(input){
 if(journeyTextError(input,{label:"Search",max:100}))return [];
 const terms=input.trim().toLocaleLowerCase("en-US").split(/\s+/).filter(Boolean);
 if(!terms.length)return [];
 return SEARCH_FEATURES.filter(item=>terms.every(t=>(item.label+" "+item.keywords).toLocaleLowerCase("en-US").includes(t))).map(item=>item.path==="/resume-center"&&(terms.includes("ats")||terms.includes("checklist")||terms.includes("description"))?{...item,label:"Resume Center · ATS check",path:RESUME_ATS_PATH}:item.path==="/internships"&&terms.some(t=>/^(?:analy|requirement|eligib)/.test(t))?{...item,label:"Internships · Analyze an Opportunity",path:INTERNSHIP_ANALYZE_PATH}:item);
}
export const isFeaturePath=path=>path===INTERNSHIP_ANALYZE_PATH||path==="/projects"||path==="/account-security"||path===RESUME_ATS_PATH||path==="/ats"||SEARCH_FEATURES.some(item=>item.path===path);
