import {opportunityInputErrors} from "./privateRecordInput.js";
import {opportunitySkillKey} from "./opportunityAssessment.js";

const array=v=>Array.isArray(v)?v:[];
const clean=v=>typeof v==="string"&&!/[\p{Cc}\p{Cf}\p{Cs}]/u.test(v)?v.normalize("NFKC").trim().replace(/\s+/gu," "):"";
const key=v=>clean(v).toLocaleLowerCase("en");
const safeLabel=(v,max=80)=>typeof v==="string"&&v.length<=max&&!!clean(v);
const unique=values=>[...new Map(values.map(v=>[key(v),v])).values()];
const limitOf=(value,fallback=12)=>Number.isInteger(value)?Math.max(0,Math.min(20,value)):fallback;

// The actual server response remains the allowlist. Alias targets must themselves
// be offered by that response; custom input is never sent just because it matches
// a substring or contains a known role/location.
const ROLE_ALIASES=Object.freeze({
 "backend developer":"Backend Engineer","back end developer":"Backend Engineer","back-end engineer":"Backend Engineer","backend development":"Backend Engineer","java backend developer":"Backend Engineer","spring boot developer":"Backend Engineer",
 "frontend developer":"Frontend Engineer","front end developer":"Frontend Engineer","front-end engineer":"Frontend Engineer","frontend development":"Frontend Engineer","ui developer":"Frontend Engineer",
 "full stack engineer":"Full-stack Engineer","full stack developer":"Full-stack Engineer","fullstack developer":"Full-stack Engineer","fullstack engineer":"Full-stack Engineer",
 "software development engineer":"Software Engineer","sde":"Software Engineer","software development intern":"Software Developer","software engineering intern":"Software Engineer","application developer":"Software Developer",
 "ai ml engineer":"AI/ML Engineer","ai/ml developer":"AI/ML Engineer","ml engineer":"Machine Learning Engineer","artificial intelligence engineer":"AI Engineer","machine learning developer":"Machine Learning Engineer","applied ai engineer":"AI Engineer",
 "data analytics":"Data Analyst","data science":"Data Scientist","data engineering":"Data Engineer","business intelligence analyst":"Data Analyst",
 "dev ops engineer":"DevOps Engineer","devops":"DevOps Engineer","cloud developer":"Cloud Engineer",
 "cyber security engineer":"Cybersecurity Engineer","cybersecurity":"Cybersecurity Engineer","security engineer":"Cybersecurity Engineer","security analyst":"Cybersecurity Engineer",
 "mobile developer":"Mobile Engineer","android developer":"Mobile Engineer","ios developer":"Mobile Engineer",
 "java development":"Java Developer","python development":"Python Developer","reactjs developer":"React Developer","react.js developer":"React Developer",
 "software test engineer":"QA Engineer","test engineer":"QA Engineer","quality assurance engineer":"QA Engineer","ui ux designer":"UI/UX Designer","ux designer":"UI/UX Designer","ui designer":"UI/UX Designer",
 "mechanical design engineer":"Mechanical Engineer","cad designer":"CAD Engineer","civil site engineer":"Site Engineer","electronics design engineer":"Electronics Engineer","embedded engineer":"Embedded Systems Engineer","embedded software engineer":"Embedded Systems Engineer","electrical design engineer":"Electrical Engineer",
 "research intern":"Research Assistant","research assistant intern":"Research Assistant"
});
const CITY_ALIASES=Object.freeze({
 "anywhere in india":"India","all india":"India","anywhere india":"India",
 "bangalore":"Bengaluru","bangaluru":"Bengaluru","vizag":"Visakhapatnam","vishakhapatnam":"Visakhapatnam","vishakapatnam":"Visakhapatnam","visakapatnam":"Visakhapatnam",
 "gurgaon":"Gurugram","cochin":"Kochi","trivandrum":"Thiruvananthapuram","bombay":"Mumbai","madras":"Chennai","calcutta":"Kolkata","bhubaneshwar":"Bhubaneswar"
});
function catalog(context,field){
 return unique(array(context?.[field]).filter(v=>safeLabel(v)&&/^[\p{L}\p{N} .,+#&()/-]+$/u.test(clean(v))).slice(0,200));
}
function resolve(value,context,field,aliases){
 const input=key(value);if(!input||!safeLabel(value))return null;
 const options=catalog(context,field);
 const exact=options.find(s=>key(s)===input);
 if(exact)return exact;
 if(!Object.hasOwn(aliases,input))return null;
 return options.find(s=>key(s)===key(aliases[input]))||null;
}
export const resolveOpportunityRole=(value,context)=>resolve(value,context,"roles",ROLE_ALIASES);
export const resolveOpportunityCity=(value,context)=>resolve(value,context,"cities",CITY_ALIASES);
function autocomplete(query,context,field,aliases,limit){
 if(typeof query!=="string"||query.length>100||(/[\p{Cc}\p{Cf}\p{Cs}]/u.test(query)))return [];
 const input=key(query),options=catalog(context,field),count=Number.isInteger(limit)?Math.max(0,Math.min(200,limit)):200;
 const display=label=>field==="cities"&&label==="India"?"Anywhere in India":label;
 const matching=label=>{
  if(!input)return true;
  const canonical=key(label),alternates=Object.entries(aliases).filter(([,target])=>key(target)===canonical).map(([alias])=>alias);
  const candidates=[canonical,...alternates];
  return candidates.some(x=>x.startsWith(input)||input.length>=2&&x.split(/[\s/-]+/).some(word=>word.startsWith(input))||input.length>=3&&x.includes(input));
 };
 // Sort by actual visible label; one-letter matching includes only a canonical
 // or vetted alias prefix. Custom text never becomes a provider parameter.
 return options.filter(matching).sort((a,b)=>display(a).localeCompare(display(b),"en",{sensitivity:"base"})).slice(0,count);
}
export const suggestOpportunityRoles=(query,context,{limit=200}={})=>autocomplete(query,context,"roles",ROLE_ALIASES,limit);
export const suggestOpportunityCities=(query,context,{limit=200}={})=>autocomplete(query,context,"cities",CITY_ALIASES,limit);

const branchDirections=Object.freeze({
 computing:["Software Engineer","Backend Engineer","Frontend Engineer","Full-stack Engineer","AI/ML Engineer","Data Analyst","Cybersecurity Engineer","DevOps Engineer","Mobile Engineer"],
 ai:["AI/ML Engineer","Data Scientist","Data Analyst","Data Engineer","AI Engineer","Research Assistant","Software Engineer"],
 electronics:["Electronics Engineer","Embedded Systems Engineer","VLSI Engineer","Instrumentation Engineer","Robotics Engineer","Electrical Engineer"],
 electrical:["Electrical Engineer","Power Systems Engineer","Renewable Energy Engineer","Instrumentation Engineer","Embedded Systems Engineer","Electronics Engineer"],
 mechanical:["Mechanical Engineer","CAD Engineer","Manufacturing Engineer","Automotive Engineer","Mechatronics Engineer","Production Engineer","Quality Engineer"],
 civil:["Civil Engineer","Structural Engineer","Construction Engineer","Site Engineer","Survey Engineer","Environmental Engineer","Design Engineer"],
 chemical:["Chemical Engineer","Process Engineer","Production Engineer","Materials Engineer","Environmental Engineer","Quality Engineer"],
 aerospace:["Aerospace Engineer","Mechanical Engineer","CAD Engineer","Materials Engineer","Manufacturing Engineer","Design Engineer"],
 biotech:["Biotechnology Engineer","Biomedical Engineer","Research Assistant","Process Engineer","Quality Engineer"],
 biomedical:["Biomedical Engineer","Biotechnology Engineer","Research Assistant","Electronics Engineer","Design Engineer"],
 industrial:["Industrial Engineer","Manufacturing Engineer","Production Engineer","Quality Engineer","Process Engineer"],
 materials:["Materials Engineer","Manufacturing Engineer","Quality Engineer","Production Engineer","Research Assistant"],
 robotics:["Robotics Engineer","Mechatronics Engineer","Embedded Systems Engineer","Instrumentation Engineer","Mechanical Engineer","Electronics Engineer"],
 environmental:["Environmental Engineer","Civil Engineer","Renewable Energy Engineer","Process Engineer","Research Assistant"],
 instrumentation:["Instrumentation Engineer","Electronics Engineer","Embedded Systems Engineer","Power Systems Engineer","Robotics Engineer","Process Engineer"],
 automobile:["Automotive Engineer","Mechanical Engineer","Mechatronics Engineer","Manufacturing Engineer","CAD Engineer","Production Engineer"]
});
const branchAliases=Object.freeze({
 "cse":"computing","cs":"computing","computer science":"computing","computer science and engineering":"computing","computer science and engineering (cse)":"computing","computer science & engineering (cse)":"computing","computer science & engineering":"computing","computer science engineering":"computing","computer engineering":"computing","information technology":"computing","it":"computing",
 "artificial intelligence":"ai","artificial intelligence and machine learning":"ai","ai and ml":"ai","ai & ml":"ai","ai/ml":"ai","data science":"ai","artificial intelligence and data science":"ai","computer science and engineering (artificial intelligence and machine learning)":"ai","computer science and engineering (ai & ml)":"ai","cse (ai & ml)":"ai","cse (ai/ml)":"ai","cse (ai ml)":"ai","cse (artificial intelligence and machine learning)":"ai","cse (data science)":"ai",
 "ece":"electronics","electronics":"electronics","electronics engineering":"electronics","electronics and communication engineering":"electronics","electronics & communication engineering":"electronics","electronics and communication":"electronics","electronics & communication":"electronics","electronics and communication engineering (ece)":"electronics",
 "eee":"electrical","ee":"electrical","electrical engineering":"electrical","electrical and electronics engineering":"electrical","electrical and electronics engineering (eee)":"electrical","electrical engineering (ee)":"electrical","electrical & electronics engineering":"electrical","electrical and electronics":"electrical","electrical & electronics":"electrical",
 "me":"mechanical","mechanical":"mechanical","mechanical engineering":"mechanical","mechanical engineering (me)":"mechanical",
 "ce":"civil","civil":"civil","civil engineering":"civil","civil engineering (ce)":"civil","chemical engineering":"chemical","chemical":"chemical",
 "aerospace engineering":"aerospace","aerospace":"aerospace","aeronautical engineering":"aerospace","biotechnology":"biotech","biotechnology engineering":"biotech","biomedical engineering":"biomedical",
 "industrial engineering":"industrial","industrial and production engineering":"industrial","production engineering":"industrial","materials engineering":"materials","materials science and engineering":"materials","metallurgical engineering":"materials","metallurgical and materials engineering":"materials",
 "robotics":"robotics","robotics engineering":"robotics","mechatronics":"robotics","mechatronics engineering":"robotics","environmental engineering":"environmental","instrumentation engineering":"instrumentation","electronics and instrumentation engineering":"instrumentation","automobile engineering":"automobile","automotive engineering":"automobile"
});
function branchCategory(value){
 const branch=key(value);
 return Object.hasOwn(branchAliases,branch)?branchAliases[branch]:null;
}
// Exact recorded skill/project technology labels support only a small starter
// connection, never qualification, career fit, or job market availability.
const roleSignals=Object.freeze({
 "Software Engineer":["Java","Python","C++","C#","JavaScript","TypeScript","Data Structures","Algorithms","Object-Oriented Programming","Git","Unit testing"],
 "Software Developer":["Java","Python","C++","C#","JavaScript","TypeScript","Data Structures","Algorithms","Git","Unit testing"],
 "Backend Engineer":["Spring Boot","Django","Flask","FastAPI","Node.js","Express","REST APIs","SQL","PostgreSQL","MySQL","MongoDB","Java"],
 "Frontend Engineer":["HTML","CSS","JavaScript","TypeScript","React","Angular","Vue","Accessibility","UI Design"],
 "Full-stack Engineer":["HTML","CSS","React","Node.js","Express","Spring Boot","Django","REST APIs","SQL","MongoDB"],
 "AI/ML Engineer":["Machine Learning","Deep Learning","Computer Vision","PyTorch","TensorFlow","Scikit-learn","Statistics","Python"],
 "AI Engineer":["Machine Learning","Deep Learning","Computer Vision","PyTorch","TensorFlow","Scikit-learn","Python"],
 "Machine Learning Engineer":["Machine Learning","Deep Learning","PyTorch","TensorFlow","Scikit-learn","Statistics","Python"],
 "Data Scientist":["Statistics","Machine Learning","Pandas","NumPy","Data Analysis","Data Visualization","Python","R"],
 "Data Analyst":["SQL","Excel","Power BI","Tableau","Data Analysis","Data Visualization","Statistics"],
 "Data Engineer":["SQL","Python","Database Management","PostgreSQL","MySQL","ETL","Apache Spark","Apache Airflow","Data pipelines"],
 "DevOps Engineer":["Linux","Bash","Docker","Kubernetes","CI/CD","Terraform","GitHub Actions","Jenkins"],
 "Cloud Engineer":["AWS","Azure","Google Cloud","Terraform","Kubernetes","Docker","Linux"],
 "Cybersecurity Engineer":["Cybersecurity","Network Security","Computer Networks","Linux","Threat modeling","Web security","OWASP"],
 "Mobile Engineer":["Kotlin","Swift","Flutter","React Native","Android","iOS","Mobile UI"],
 "Java Developer":["Java","Spring Boot"],"Java Intern":["Java","Spring Boot"],"Python Developer":["Python","Django","Flask","FastAPI"],"C++ Developer":["C++"],"React Developer":["React"],
 "QA Engineer":["Unit testing","Testing","Debugging","JUnit","pytest","Software testing","Automation testing"],
 "UI/UX Designer":["Figma","UI Design","UX Research","Accessibility","Design Thinking"],
 "Mechanical Engineer":["CAD","AutoCAD","SolidWorks","CATIA","ANSYS","Finite Element Analysis","Thermodynamics","Fluid Mechanics","Engineering Drawing"],
 "CAD Engineer":["CAD","AutoCAD","SolidWorks","CATIA","Engineering Drawing"],"Design Engineer":["CAD","AutoCAD","SolidWorks","CATIA","Engineering Drawing","Finite Element Analysis"],
 "Civil Engineer":["Structural Analysis","Surveying","Building Information Modeling","Revit","AutoCAD","Geotechnical Engineering","Civil Engineering"],
 "Structural Engineer":["Structural Analysis","Finite Element Analysis","ANSYS","Geotechnical Engineering"],"Construction Engineer":["Civil Engineering","Surveying","Building Information Modeling","Revit","Geotechnical Engineering"],"Site Engineer":["Civil Engineering","Surveying","Geotechnical Engineering","Building Information Modeling"],"Survey Engineer":["Surveying","Civil Engineering","Geotechnical Engineering"],
 "Electrical Engineer":["Electrical Circuits","Power Systems","Control Systems","Power Electronics","Renewable Energy","Instrumentation"],
 "Electronics Engineer":["Digital Electronics","Analog Electronics","PCB Design","Electrical Circuits","Signal Processing"],
 "Embedded Systems Engineer":["Embedded Systems","Microcontrollers","Arduino","Raspberry Pi","C","C++","PCB Design"],
 "VLSI Engineer":["Verilog","VHDL","Digital Electronics","VLSI"],"Instrumentation Engineer":["Instrumentation","Control Systems","PLC","Signal Processing","Electrical Circuits"],
 "Power Systems Engineer":["Power Systems","Electrical Circuits","Renewable Energy","Power Electronics"],"Renewable Energy Engineer":["Renewable Energy","Power Systems","Electrical Circuits","Thermodynamics"],
 "Robotics Engineer":["Robotics","Control Systems","Microcontrollers","Embedded Systems","PLC","Arduino"],"Mechatronics Engineer":["Robotics","Control Systems","PLC","CAD","Embedded Systems","Microcontrollers"],
 "Automotive Engineer":["Automotive Engineering","CAD","SolidWorks","CATIA","Thermodynamics","Fluid Mechanics","Control Systems"],
 "Aerospace Engineer":["Aerospace Engineering","CAD","ANSYS","Finite Element Analysis","Fluid Mechanics","Thermodynamics"],
 "Manufacturing Engineer":["Manufacturing","Quality Control","CAD","PLC","Supply Chain"],"Production Engineer":["Manufacturing","Quality Control","Process Design","Supply Chain"],"Quality Engineer":["Quality Control","Manufacturing","Quality Assurance"],
 "Industrial Engineer":["Manufacturing","Quality Control","Supply Chain","Process Design"],"Chemical Engineer":["Chemical Engineering","Process Design","Thermodynamics","Laboratory Safety"],"Process Engineer":["Process Design","Chemical Engineering","Thermodynamics","Manufacturing"],
 "Environmental Engineer":["Environmental Engineering","Fluid Mechanics","Civil Engineering","Water Resources","Renewable Energy"],"Materials Engineer":["Materials Engineering","Finite Element Analysis","Laboratory Safety","Manufacturing","Quality Control"],
 "Biomedical Engineer":["Biomedical Engineering","Instrumentation","Electronics","Signal Processing","Laboratory Safety"],"Biotechnology Engineer":["Biotechnology","Laboratory Safety","Bioprocess Engineering","Research"],"Research Assistant":["Research","Laboratory Safety","Statistics"]
});
const clusters=Object.freeze({"Software Engineer":"software","Software Developer":"software","AI/ML Engineer":"ai","AI Engineer":"ai","Machine Learning Engineer":"ai","Java Developer":"java","Java Intern":"java"});
const fallbackRoles=["Software Engineer","Mechanical Engineer","Civil Engineer","Electronics Engineer","Data Analyst","Research Assistant","Electrical Engineer","Backend Engineer","Chemical Engineer"];
const normalizedTerms=values=>unique(array(values).filter(x=>safeLabel(x)).slice(0,100).map(x=>clean(x)));
function projectTerms(projects){
 const index=[];
 for(const p of array(projects).slice(0,100)){
  if(!p||!["IN_PROGRESS","COMPLETED"].includes(p.status))continue;
  const name=safeLabel(p.projectName??p.name,150)?clean(p.projectName??p.name):"";
  if(!name)continue;
  const skills=normalizedTerms(p.techStack).slice(0,30);
  if(skills.length)index.push({name,skills});
 }
 return index;
}
const actualGoal=(profile,context)=>profile?.exploring===true?null:resolveOpportunityRole(profile?.dreamRole??profile?.role,context);
export function suggestedOpportunityRoles(context,profile=null,projects=null,{limit=6,internship=false}={}){
 const options=catalog(context,"roles"),count=Math.min(6,limitOf(limit,6)),goal=actualGoal(profile,context);
 const branch=branchCategory(profile?.branch),branchRoles=branch?branchDirections[branch]:[],skills=normalizedTerms(profile?.skills),projectEvidence=projectTerms(projects);
 const choices=options.map((role,index)=>{
  const cues=new Set((roleSignals[role]||[]).map(opportunitySkillKey));
  const matches=skills.filter(s=>cues.has(opportunitySkillKey(s)));
  const related=projectEvidence.map(p=>({name:p.name,skills:p.skills.filter(s=>cues.has(opportunitySkillKey(s)))})).filter(p=>p.skills.length);
  const projectSkills=unique(related.flatMap(p=>p.skills)),projectNames=unique(related.map(p=>p.name)).slice(0,3);
  const saved=role===goal,branchIndex=branchRoles.indexOf(role),branchCue=branchIndex>=0;
  const sources=[...(saved?["Recorded target role"]:[]),...(branchCue?["Recorded branch"]:[]),...(matches.length?["Recorded skills"]:[]),...(projectSkills.length?["Recorded project technologies"]:[])];
  const rationale=[...(saved?["Your recorded target role."]:[]),...(branchCue?["An exploratory direction related to your recorded branch."]:[]),...(matches.length?["Recorded skill connections: "+matches.slice(0,4).join(", ")+"."]:[]),...(projectSkills.length?["Recorded project technology connections: "+projectSkills.slice(0,4).join(", ")+"."]:[])];
  const directSpecialty=["Java Developer","Java Intern","Python Developer","C++ Developer","React Developer"].includes(role)&&(matches.length>0||projectSkills.length>0);
  const rank=(saved?1000:0)+(branchCue?8-branchIndex*.5:0)+Math.min(matches.length,6)*7+Math.min(projectSkills.length,4)*6+(directSpecialty?4:0)+(internship&&role==="Java Intern"?1:0);
  return {role,label:role,reason:rationale.join(" ")||"A generic catalog direction to explore; no matching personal evidence was inferred.",sources:sources.length?sources:["Generic exploration"],matchedSkills:matches,projectSkills,projectNames,kind:saved?"target":sources.length?"suggested":"explore",rank,index};
 }).filter(row=>internship||row.role!=="Java Intern"||row.role===goal);
 const ranked=choices.filter(row=>row.kind!=="explore").sort((a,b)=>b.rank-a.rank||a.index-b.index);
 const generic=[...choices.filter(row=>row.kind==="explore")].sort((a,b)=>{
  const ai=fallbackRoles.indexOf(a.role),bi=fallbackRoles.indexOf(b.role);
  return (ai<0?999:ai)-(bi<0?999:bi)||a.index-b.index;
 });
 const result=[],used=new Set();
 for(const row of [...ranked,...generic]){
  const cluster=clusters[row.role]||row.role;
  if(used.has(cluster))continue;
  used.add(cluster);
  const {role,label,reason,sources,matchedSkills,projectSkills,projectNames,kind}=row;
  // Ranking details are deliberately not shown as aptitude, fit or confidence.
  result.push({role,label,reason,sources,matchedSkills,projectSkills,projectNames,kind});
  if(result.length>=count)break;
 }
 return count===0?[]:result;
}
export const EMPTY_OPPORTUNITY_FILTERS=Object.freeze({role:"",city:"",workMode:"",employmentType:"",experience:"",dreamCompany:""});
/** Search inputs intentionally start and reset blank. Profile drives suggestion
 * chips and optional matching only, never a preselected provider query. */
export function defaultOpportunityFilters(){return {...EMPTY_OPPORTUNITY_FILTERS};}
export const resetOpportunityFilters=defaultOpportunityFilters;
export function validateOpportunitySearch(filters,context,internship=false){
 const input={...EMPTY_OPPORTUNITY_FILTERS,...(filters&&typeof filters==="object"?filters:{})};
 const role=resolveOpportunityRole(input.role,context),city=resolveOpportunityCity(input.city,context);
 const canonical={role:role||"",city:city||"",workMode:input.workMode,employmentType:internship?"":input.employmentType,experience:input.experience,dreamCompany:typeof input.dreamCompany==="string"?input.dreamCompany:""};
 const errors=opportunityInputErrors(canonical,context,internship);
 if(!role)errors.role="Choose a listed public role or an exact supported alias. Custom roles can be typed for exploration, but cannot be sent to live search.";
 if(!city)errors.city="Choose a listed location or an exact supported city alias.";
 const ok=!Object.values(errors).some(Boolean);
 return {ok,errors,filters:canonical,payload:ok?{role,city,workMode:canonical.workMode,employmentType:internship?"INTERN":canonical.employmentType,experience:canonical.experience,dreamCompany:""}:null};
}
/** Pure current-session helper; caller keeps this list in account-keyed memory.
 * No company text, profile, raw input or stored search history is retained. */
export function rememberOpportunitySearch(recent,filters,context,internship=false){
 const current=validateOpportunitySearch(filters,context,internship);
 const items=[...(current.ok?[{...current.filters,dreamCompany:""}]:[]),...array(recent).slice(0,5).flatMap(v=>{
  const old=validateOpportunitySearch(v,context,internship);return old.ok?[{...old.filters,dreamCompany:""}]:[];
 })],seen=new Set();
 return items.filter(item=>{const id=JSON.stringify(item);if(seen.has(id))return false;seen.add(id);return true;}).slice(0,5);
}

/** Local filter of literal opportunity titles only. No employer, department,
 * timetable, or internship category is inferred from a company/query/profile. */
export const INTERNSHIP_CATEGORIES=Object.freeze([
 {id:"",label:"All internships"},{id:"research",label:"Research internship"},{id:"summer",label:"Summer internship"},{id:"winter",label:"Winter internship"},{id:"semester",label:"Semester internship"},
 {id:"government",label:"Government / public-sector internship"},{id:"industrial-training",label:"Industrial training"},{id:"industry",label:"Industry internship"},{id:"academic",label:"Academic internship"},{id:"unknown",label:"Category not specified"}
]);
const intern="intern(?:ships?|s)?";
const titleModifiers="research|technical|software|engineering|engineer|developer|data|science|scientist|analyst|mechanical|civil|electrical|electronics|chemical|ai|ml|machine|learning|lab|laboratory|academic|student|graduate|design";
const categoryPattern=phrase=>new RegExp("\\b(?:"+phrase+")(?:[ -]+(?:"+titleModifiers+")){0,3}[ -]+"+intern+"\\b","i");
const titlePatterns=Object.freeze({
 research:[categoryPattern("research|r&d|research and development"),/\bresearch fellowship\b/i],
 summer:[categoryPattern("summer"),/\binternship\s*[-–:]?\s*summer\b/i],
 winter:[categoryPattern("winter"),/\binternship\s*[-–:]?\s*winter\b/i],
 semester:[categoryPattern("semester(?:-long)?"),/\binternship\s*[-–:]?\s*semester\b/i],
 government:[categoryPattern("government|public sector|public-sector|psu")],
 "industrial-training":[/\bindustrial training\b/i],
 industry:[/\b(?:industry|industrial) intern(?:ship)?\b/i],
 academic:[categoryPattern("academic|university")]
});
export function classifyInternshipTitle(title){
 if(!safeLabel(title,200))return ["unknown"];
 const value=clean(title);
 const matches=Object.entries(titlePatterns).filter(([,patterns])=>patterns.some(pattern=>pattern.test(value))).map(([id])=>id);
 return matches.length?matches:["unknown"];
}
export function matchesInternshipCategory(job,category){
 const raw=key(category);
 if(!raw||raw==="all"||raw==="all internships")return true;
 const target=INTERNSHIP_CATEGORIES.find(item=>key(item.id)===raw||key(item.label)===raw);
 return !!target&&classifyInternshipTitle(typeof job==="string"?job:job?.title).includes(target.id);
}
