// Reviewed, working internal student pages. Never navigate using arbitrary user input.
export const SEARCH_FEATURES=Object.freeze([
 ["Home","/dashboard","dashboard"],["My Profile","/profile","student profile"],["Edit Profile","/profile/edit","preferences student year"],["Career Progress","/progress","progress tracker milestones"],["Career Copilot","/copilot","guidance career intelligence insights career mentor coaching speaking"],["Skill Gap Analysis","/skill-gap","skills"],["Career Roadmap","/roadmap","learning plan"],["Learning Resources","/resources","study courses"],["Project Portfolio","/projects","private work"],["Project Intelligence","/project-intelligence","github repository evidence"],["Resume Center","/resume-center","resume analysis CV PDF"],["ATS Preparation","/ats","ATS analysis checklist"],["Resume Refinement","/resume-refinement","resume draft editing"],["Jobs","/jobs","job recommendations"],["Internships","/internships","internship opportunities"],["Internship Analyzer","/internship-analyzer","requirements"],["Application Tracker","/application-tracker","job applications"],["Interview Prep","/interview-prep","practice interview questions"],["Account Security","/account-security","settings password privacy"]
].map(([label,path,keywords])=>Object.freeze({label,path,keywords})));
export function searchFeatures(input){
 if(typeof input!=="string"||input.length>100)return [];
 const terms=input.trim().toLocaleLowerCase("en-US").split(/\s+/).filter(Boolean);
 if(!terms.length)return [];
 return SEARCH_FEATURES.filter(item=>terms.every(t=>(item.label+" "+item.keywords).toLocaleLowerCase("en-US").includes(t)));
}
export const isFeaturePath=path=>SEARCH_FEATURES.some(item=>item.path===path);
