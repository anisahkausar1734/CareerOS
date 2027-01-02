import {containsControl} from "./journeyInputs.js";
// Local suggestions only. Each selected tag is student-declared practice, not verified mastery.
export const SKILL_LIMIT=80, SKILL_LENGTH=80;
export const SKILL_CATALOG=Object.freeze([
 "C","C++","C#","Java","Python","JavaScript","TypeScript","Kotlin","Swift","Go","Rust","R","MATLAB","HTML","CSS","React","Angular","Vue","Node.js","Express","Spring Boot","Django","Flask","FastAPI",".NET","REST APIs","GraphQL","SQL","MySQL","PostgreSQL","MongoDB","SQLite","Redis","Git","GitHub","Linux","Bash","Docker","Kubernetes","AWS","Azure","Google Cloud","CI/CD","Unit testing","Debugging","Data Structures","Algorithms","Object-Oriented Programming","Operating Systems","Computer Networks","Database Management","Cybersecurity","Network Security","Machine Learning","Deep Learning","Computer Vision","OpenCV","PyTorch","TensorFlow","Scikit-learn","Pandas","NumPy","Data Analysis","Data Visualization","Statistics","Probability","Excel","Power BI","Tableau","Figma","UI Design","UX Research","Accessibility","Technical Writing","Communication","Public Speaking","Presentation","Teamwork","Project Management","Research","Problem Solving","Critical Thinking","CAD","AutoCAD","SolidWorks","CATIA","ANSYS","Finite Element Analysis","Engineering Drawing","Thermodynamics","Fluid Mechanics","Structural Analysis","Surveying","Building Information Modeling","Revit","Civil Engineering","Geotechnical Engineering","Electrical Circuits","Digital Electronics","Analog Electronics","Embedded Systems","Microcontrollers","Arduino","Raspberry Pi","Verilog","VHDL","PCB Design","Control Systems","Signal Processing","Robotics","PLC","Instrumentation","Power Systems","Renewable Energy","Chemical Engineering","Process Design","Laboratory Safety","Quality Control","Manufacturing","Supply Chain","Accounting","Market Research","Economics","Product Management","Design Thinking","Documentation"
]);
const clean=value=>typeof value==="string"?value.trim().replace(/\s+/g," "):"";
const key=value=>clean(value).toLocaleLowerCase("en");
export function normalizeSkills(values,limit=SKILL_LIMIT){
 const unique=new Map();
 for(const value of Array.isArray(values)?values:[]){
   const label=clean(value);
   if(label&&label.length<=SKILL_LENGTH&&!unique.has(key(label))&&unique.size<Math.min(SKILL_LIMIT,limit))unique.set(key(label),label);
 }
 return [...unique.values()];
}
export function suggestSkills(query,selected=[],limit=8){
 const q=key(query);if(!q)return [];
 const used=new Set(normalizeSkills(selected).map(key));
 const start=SKILL_CATALOG.filter(s=>key(s).startsWith(q)&&!used.has(key(s)));
 // Prefix suggestions first, then words within longer names.
 const rest=SKILL_CATALOG.filter(s=>!key(s).startsWith(q)&&key(s).split(/[\s/-]+/).some(w=>w.startsWith(q))&&!used.has(key(s)));
 return [...start,...rest].slice(0,Math.min(8,Math.max(0,limit)));
}
export function addSkill(values,value,limit=SKILL_LIMIT,noun="skill"){
 const list=normalizeSkills(values,limit),label=clean(value);
 if(typeof value!=="string"||containsControl(value))return {values:list,error:"Use a single-line "+noun+" without control characters."};
 if(!label)return {values:list,error:"Type a "+noun+" first."};
 if(!/[\p{L}\p{Nd}]/u.test(label))return {values:list,error:"Enter a "+noun+" containing at least one letter or digit."};
 if(label.length>SKILL_LENGTH)return {values:list,error:"Each "+noun+" can contain up to 80 characters."};
 if(list.some(x=>key(x)===key(label)))return {values:list,error:"That "+noun+" is already added."};
 if(list.length>=limit)return {values:list,error:"You can add up to "+limit+" "+(noun==="technology"?"technologies":"skills")+"."};
 return {values:[...list,label],error:""};
}
