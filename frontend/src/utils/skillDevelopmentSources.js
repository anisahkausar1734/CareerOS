import {skillKey,terms,priorityForReport} from "./skillDevelopment.js";

// Manually verified on 24 Dec 2026 from each named official provider. No API
// fetch, sign-up, enrollment, scraping, affiliations or guarantees.
// Links are fixed curated values; the page never appends profile/skill data.
export const reviewedDate="24 Dec 2026";
const harvard=(id,title,slug,tags,roles,level="Foundations",prerequisite=null)=>({
 id,title,provider:"Harvard CS50",url:`https://cs50.harvard.edu/${slug}/`,source:`https://cs50.harvard.edu/${slug}/certificate/`,tags,roles,level,prerequisite,
 cost:"Free OpenCourseWare + optional free CS50 course certificate after required work earns at least 70% each. The separate verified edX certificate costs money; not required."
});
const software=["Backend Engineer","Software Engineer","Full-stack Engineer","Frontend Engineer","Mobile Engineer"];
const data=["Data Analyst","Data Scientist","AI/ML Engineer","Data Engineer"];
export const courses=Object.freeze([
 harvard("cs50x","CS50x: Introduction to Computer Science","x",["DSA","Programming language (Java/Python/C++/C#/Go/JavaScript)","Backend language/runtime (Java/Python/Go/C#/Node.js)","Backend language/runtime (Java/Python/Node.js/Go/C#)"],software),
 harvard("cs50p","CS50: Introduction to Programming with Python","python",["Python","Testing","Data language (Python or R)"],[...data,"Software Engineer","Backend Engineer","Full-stack Engineer"]),
 harvard("cs50sql","CS50: Introduction to Databases with SQL","sql",["SQL","Relational databases","Data modeling"],[...software,...data]),
 {id:"fccweb",title:"Web Design with HTML, CSS and JavaScript",provider:"freeCodeCamp",url:"https://www.freecodecamp.org/learn/html-css-javascript",source:"https://www.freecodecamp.org/news/christmas-presents-from-the-freecodecamp-community-to-help-you-crush-it-in-2027/",tags:["HTML","CSS","JavaScript","Responsive design","Accessibility"],roles:["Frontend Engineer","Full-stack Engineer"],level:"Foundations",cost:"Free curriculum and optional free exam-based certification. Provider's Dec 23 update says the exam requires a pass, registration limited to one every 30 days; first 2027 exam date announced as Feb 2. Check current schedule."},
 harvard("cs50web","CS50: Web Programming with Python and JavaScript","web",["REST APIs","Testing","Authentication & authorization","Backend framework","Backend framework (Spring Boot/Django/FastAPI/Express/ASP.NET)","Build & deployment"],["Backend Engineer","Full-stack Engineer","Frontend Engineer"],"After programming foundations","CS50x or prior programming experience; verify this yourself first. Course uses Python/Django and JavaScript."),
 {id:"cisco-network",title:"Networking Basics",provider:"Cisco Networking Academy",url:"https://www.netacad.com/courses/networking-basics?courseLang=en-US",source:"https://www.cisco.com/site/us/en/learn/training-certifications/certifications/support-technician/faq.html",tags:["Networking"],roles:["DevOps Engineer","Cybersecurity Engineer"],level:"Foundations",cost:"Free self-paced training with course badge. Cisco CCST exam is separate and paid (official FAQ US$125, regional pricing); no need to buy it."},
 {id:"cisco-security",title:"Introduction to Cybersecurity",provider:"Cisco Networking Academy",url:"https://www.netacad.com/courses/introduction-to-cybersecurity?courseLang=en-US",source:"https://www.cisco.com/site/us/en/learn/training-certifications/certifications/support-technician/faq.html",tags:["Security fundamentals"],roles:["Cybersecurity Engineer","DevOps Engineer"],level:"Foundations",cost:"Free self-paced training with course badge. Cisco CCST exam is separate and paid (official FAQ US$125, regional pricing); no need to buy it."},
 {id:"android",title:"Android Basics with Compose",provider:"Android Developers (Google)",url:"https://developer.android.com/courses/android-basics-compose/course",source:"https://developer.android.com/courses/android-basics-compose/course",tags:["Mobile UI","Mobile language (Kotlin/Swift/Dart/JavaScript/Java)","Mobile platform (Android/iOS/Flutter/React Native)","Mobile persistence","Testing"],roles:["Mobile Engineer"],level:"Foundations",cost:"Public self-paced training materials, no paid exam or certificate promised. Basic computer skills and a computer supporting Android Studio are needed. Choose this if you want Android/Kotlin."}
]);
export function credentialOptions(report){
 if(!priorityForReport(report)||!Array.isArray(report.missingSkills)||!report.missingSkills.length)return [];
 const gaps=terms(report.missingSkills),declared=terms(report.currentSkills).map(skillKey);
 const programming=declared.some(s=>["java","python","javascript","typescript","c","c++","c#","go","kotlin","swift"].includes(s));
 const chosen=[];
 // Foundation-first: prioritise current learning order, stable catalogue order.
 const ordered=terms([...(Array.isArray(report.learningOrder)?report.learningOrder.map(x=>x?.skill):[]),...gaps]).filter(s=>gaps.some(g=>skillKey(g)===skillKey(s)));
 for(const gap of ordered){
  for(const c of courses){
   if(chosen.length>=3)return chosen;
   if(chosen.some(x=>x.id===c.id)||!c.roles.includes(report.targetRole)||!c.tags.some(t=>skillKey(t)===skillKey(gap))||(c.prerequisite&&!programming))continue;
   chosen.push({...c,related:gap});
  }
 }
 return chosen;
}
const occupations={
 "Backend Engineer":["Software Developers","https://www.onetonline.org/link/summary/15-1252.00"],
 "Software Engineer":["Software Developers","https://www.onetonline.org/link/summary/15-1252.00"],
 "Full-stack Engineer":["Web Developers","https://www.onetonline.org/link/summary/15-1254.00"],
 "Frontend Engineer":["Web Developers","https://www.onetonline.org/link/summary/15-1254.00"],
 "Mobile Engineer":["Software Developers","https://www.onetonline.org/link/summary/15-1252.00"],
 "Data Scientist":["Data Scientists","https://www.onetonline.org/link/summary/15-2051.00"],
 "DevOps Engineer":["Software Developers (includes related infrastructure titles)","https://www.onetonline.org/link/summary/15-1252.00"],
 "Cybersecurity Engineer":["Information Security Analysts","https://www.onetonline.org/link/summary/15-1212.00"]
};
export function occupationSource(role){const v=Object.hasOwn(occupations,role)?occupations[role]:null;return v?{title:v[0],url:v[1],updated:"2026"}:null;}
