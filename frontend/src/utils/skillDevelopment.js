import {explorationDirections} from "./careerExploration.js";
import {guidanceTiming} from "./guidanceTiming.js";
// A conservative subset of role-coverage-v1 foundation terms, not a second
// coverage evaluator. Exact aliases identify starter connections only.
const foundations={
 "Backend Engineer":["Java","Python","Go","C#","Node.js","SQL","Relational databases","Git","REST APIs","DSA","Testing"],
 "Frontend Engineer":["HTML","CSS","JavaScript","Responsive design","Git","React","Vue","Angular","Accessibility"],
 "Full-stack Engineer":["HTML","CSS","JavaScript","React","Vue","Angular","Java","Python","Node.js","Go","C#","REST APIs","SQL","Git"],
 "Software Engineer":["Java","Python","C++","C#","Go","JavaScript","TypeScript","C","DSA","OOP","Git","SQL","Testing"],
 "AI/ML Engineer":["Python","SQL","Git","Statistics","Data preprocessing","Machine learning","DSA"],
 "Data Scientist":["Python","R","SQL","Statistics","Data preprocessing","Data visualization","Machine learning"],
 "Data Analyst":["SQL","Spreadsheets","Statistics","Data preprocessing","Data visualization"],
 "Data Engineer":["Python","SQL","Relational databases","Git","Data modeling","Data pipelines"],
 "DevOps Engineer":["Linux","Networking","Git","Automation scripting","Docker","CI/CD"],
 "Cybersecurity Engineer":["Networking","Linux","Security fundamentals","Automation scripting","Authentication & authorization","Git"],
 "Mobile Engineer":["Kotlin","Swift","Dart","JavaScript","TypeScript","Java","Android","iOS","Flutter","React Native","Mobile UI","Git","REST APIs","Testing"]
};
const key=s=>typeof s==="string"?s.trim().toLowerCase().replace(/\s+/g," "):"";
const aliases={
 "python3":"python","python programming":"python","java programming":"java","js":"javascript","javascript programming":"javascript","ts":"typescript","cpp":"c++","csharp":"c#","golang":"go","r language":"r","c language":"c","nodejs":"node.js","node js":"node.js","node":"node.js",
 "git version control":"git","structured query language":"sql","sql queries":"sql","mysql":"relational databases","postgresql":"relational databases","postgres":"relational databases","sqlite":"relational databases","rdbms":"relational databases",
 "data structures and algorithms":"dsa","data structures & algorithms":"dsa","algorithms and data structures":"dsa","object oriented programming":"oop","object-oriented programming":"oop","unit testing":"testing","software testing":"testing","integration testing":"testing","junit":"testing","pytest":"testing",
 "rest":"rest apis","rest api":"rest apis","restful api":"rest apis","restful apis":"rest apis","api integration":"rest apis","html5":"html","css3":"css","reactjs":"react","react.js":"react","react js":"react","vuejs":"vue","vue.js":"vue","angularjs":"angular","responsive web design":"responsive design","web accessibility":"accessibility","a11y":"accessibility",
 "statistics and probability":"statistics","probability and statistics":"statistics","statistical analysis":"statistics","data cleaning":"data preprocessing","data wrangling":"data preprocessing","visualization":"data visualization","matplotlib":"data visualization","seaborn":"data visualization","ml":"machine learning","excel":"spreadsheets","google sheets":"spreadsheets","microsoft excel":"spreadsheets","database design":"data modeling","data modelling":"data modeling","etl":"data pipelines","elt":"data pipelines",
 "unix":"linux","computer networks":"networking","tcp/ip":"networking","networking fundamentals":"networking","bash":"automation scripting","powershell":"automation scripting","shell scripting":"automation scripting","containers":"docker","containerization":"docker","ci cd":"ci/cd","github actions":"ci/cd","jenkins":"ci/cd","cybersecurity fundamentals":"security fundamentals","information security":"security fundamentals","access control":"authentication & authorization","authentication and authorization":"authentication & authorization","android development":"android","ios development":"ios","mobile app ui":"mobile ui"};
export const skillKey=s=>Object.hasOwn(aliases,key(s))?aliases[key(s)]:key(s);
export const terms=values=>[...new Map((Array.isArray(values)?values:[]).filter(v=>typeof v==="string"&&v.trim()).slice(0,100).map(v=>[skillKey(v),v.trim()])).values()];
export function skillDirections(currentSkills,supportedRoles){
 const declared=terms(currentSkills);
 return explorationDirections(supportedRoles).map(direction=>{
  const starter=new Set((foundations[direction.title]||[]).map(skillKey));
  return {...direction,connections:declared.filter(s=>starter.has(skillKey(s)))};
 });
}
export function startingPoint(report,profile,calendarYear){
 const status=report?.analysisStatus;
 const skills=terms(report?.currentSkills);
 const timing=guidanceTiming(profile,calendarYear);
 const direction=skillDirections(skills,report?.supportedRoles).find(x=>x.title===report?.targetRole);
 const pause=profile?.weeklyHours===0;
 if(status==="PROFILE_REQUIRED")return {title:"Start with your own starting point",text:"Set a display name and optional preferences. You do not need a résumé, project, skills or final goal to begin.",actions:[{label:"Set up my profile",path:"/profile-setup"}],timing,pause};
 if(status==="ROLE_REQUIRED")return {title:skills.length?"Discover your skill directions":"Every journey starts with one small step",text:skills.length?"Your recorded skills can connect to several starter pathways. Explore them before choosing a role; these connections do not measure ability or fit.":"No skills are recorded yet. That is not a score or a judgment. Try one small activity and notice what feels interesting.",activity:skills.length?"Choose one connected direction and try its starter task, then note what you enjoyed.":"Try a tiny Python starter: use fictional task names, print one and change it. You do not have to choose a career before experimenting.",actions:[{label:"Browse all career directions",path:"/roadmap?view=explore"},{label:"Try a beginner activity",path:"/resources?topic=Practice%20Python"},{label:"Add practiced skills (optional)",path:"/profile/edit"}],timing,pause,directions:skillDirections(skills,report?.supportedRoles),skills};
 if(status==="SKILLS_REQUIRED")return {title:"Start with a foundation for "+(report.targetRole||"your selected role"),text:"No practiced skills have been recorded. Unlisted skills may still be known; there is no score yet.",activity:direction?.task||"Try a tiny sample of your target role's foundation and write down what you learned.",actions:[{label:"Open Career Roadmap",path:"/roadmap"},{label:"View role foundations",path:"/resources"},{label:"Add practiced skills (optional)",path:"/profile/edit"}],timing,pause};
 if(status==="UNSUPPORTED_ROLE")return {title:"Your direction is valid",text:"CareerOS does not have a reviewed skill rubric for this selected role. Keep your goal, explore the supported technical pathways if useful, or try general learning resources. No coverage score is generated.",actions:[{label:"Browse reviewed directions (optional)",path:"/roadmap?view=explore"},{label:"General learning resources",path:"/resources"},{label:"Update my goal or skills",path:"/profile/edit"}],timing,pause};
 return {title:"No current report available",text:"Try refreshing before using personalised guidance.",actions:[],timing,pause};
}
export function validSkillReport(report){
 if(!report||!["READY","PROFILE_REQUIRED","ROLE_REQUIRED","UNSUPPORTED_ROLE","SKILLS_REQUIRED"].includes(report.analysisStatus))return false;
 if(!Array.isArray(report.currentSkills)||!Array.isArray(report.supportedRoles))return false;
 if(report.analysisStatus!=="READY")return true;
 return typeof report.targetRole==="string"&&!!report.targetRole.trim()&&typeof report.saved==="boolean"&&
 ["matchedSkills","missingSkills","learningOrder","coreSkills","advancedSkills","unmappedSkills"].every(name=>Array.isArray(report[name]));
}
export function priorityForReport(report){
 if(report?.analysisStatus!=="READY")return null;
 const missing=terms(report.missingSkills),match=terms(report.matchedSkills),missingKeys=new Set(missing.map(skillKey));
 const learning=Array.isArray(report.learningOrder)?report.learningOrder.map(x=>x?.skill):[];
 const first=[...learning,...terms(report.prioritySkills),...missing].find(s=>missingKeys.has(skillKey(s)));
 if(first)return {skill:first,kind:"not-recorded",reason:"This is the first current gap in your role's learning order. It may be a skill you already know but have not recorded."};
 const review=match[0];
 return review?{skill:review,kind:"review",reason:"No unrecorded requirements remain in this rubric. Choose a recorded skill to demonstrate and test it in practice."}:null;
}
export function practiceTask(skill){
 const s=skillKey(skill);
 if(["sql","relational databases","data modeling"].includes(s))return "Create two tiny fictional tables, write a filtered or joined query, then check an empty-result case. Save the query and explain it.";
 if(s==="git")return "Create a local practice repository, make two small commits, compare changes, and explain how you would undo one safely.";
 if(s==="testing")return "Take a tiny function and write one normal-case test, one boundary test and one invalid-input test. Explain each expected result.";
 if(s==="dsa")return "Choose a small list or search problem, solve it yourself, test empty and repeated inputs, explain time and space cost.";
 if(["html","css","javascript","responsive design","accessibility"].includes(s)||s.includes("frontend framework"))return "Build a small study checklist with fictional tasks; test keyboard navigation, narrow-screen layout and one invalid input.";
 if(["rest apis","http","authentication & authorization"].includes(s)||s.includes("backend framework"))return "Sketch or implement one local study-tracker endpoint with synthetic records. Validate input and test both valid and rejected requests.";
 if(["statistics","data visualization","data preprocessing","spreadsheets","data quality"].includes(s))return "Make a tiny fictional dataset, clean or summarise it, then explain one meaningful result and one limitation.";
 if(["machine learning","model evaluation","scikit-learn","feature engineering","deep learning"].includes(s))return "Use a small synthetic dataset, compare a simple baseline and one model, and explain the evaluation result and its limits.";
 if(["networking","security fundamentals","threat modeling","web security"].includes(s))return "Draw a toy application's data flow or local network, identify where access or data can fail, and describe safe checks in your own test environment.";
 if(["linux","automation scripting","docker","ci/cd","observability"].includes(s))return "Create a small local test script or service, run it with a success and failure case, and document the output. No cloud deployment needed.";
 if(s.includes("mobile")||["android","ios","kotlin","swift","dart","flutter","react native"].includes(s))return "Sketch a simple offline study checklist, handle an empty state and one invalid entry, and test the interaction on a small screen.";
 return "Make one tiny local example using this topic. Test a successful result and one edge case, then explain what you changed and why.";
}
export function minimalPortfolio(rows){
 if(!Array.isArray(rows))return null;
 return rows.slice(0,100).filter(p=>p&&["PLANNED","IN_PROGRESS","COMPLETED","ARCHIVED"].includes(p.status)&&typeof p.projectName==="string"&&p.projectName.trim()).map(p=>({name:p.projectName.trim().slice(0,150),status:p.status,techStack:terms(p.techStack)}));
}
export function projectSuggestion(report,portfolio){
 const priority=priorityForReport(report);
 if(!priority)return null;
 const skill=priority.skill;
 const usable=Array.isArray(portfolio)?portfolio.filter(p=>p.status==="IN_PROGRESS"||p.status==="COMPLETED"):null;
 const existing=usable?.find(p=>p.techStack.some(t=>skillKey(t)===skillKey(skill)));
 return {title:existing?"Extend "+existing.name+" (if useful)":"Build a small "+skill+" practice artifact",skill,task:existing?"Apply the small "+skill+" practice task to one isolated feature if it fits. Document the change, its test and the actual result (including limitations).":"Turn the small "+skill+" activity into one reproducible artifact: include sample input/output, one edge-case test and a short README explaining what you learned.",reason:existing?"Your private portfolio lists this technology for that project. No project quality or repository was inspected. Choose a small extension only if it fits.":usable===null?"Portfolio evidence is unavailable. This standalone practice suggestion comes from the current skills report.":"Use a small standalone exercise or apply it to suitable existing work. No project quality or repository was inspected.",path:"/projects"};
}
