import {RESUME_ROLES} from "./resumeCenterReview.js";

/** Curated job-title suggestions, not a job market inventory or role rubric. */
export const REFINEMENT_ROLE_TITLES=Object.freeze([...new Set([
 ...RESUME_ROLES,
 "AI Engineer","Machine Learning Engineer","Applied AI Engineer","Computer Vision Engineer","NLP Engineer","MLOps Engineer","AI Research Intern","Applied Scientist","Software Developer","Software Development Intern","Backend Developer","Frontend Developer","Full Stack Developer","Web Developer","Application Developer","Android Developer","iOS Developer","Systems Engineer","Cloud Engineer","Cloud Architect","Platform Engineer","Site Reliability Engineer","QA Engineer","Software Test Engineer","Automation Test Engineer","Security Analyst","Security Engineer","SOC Analyst","Network Engineer","Database Administrator","Business Intelligence Analyst","Analytics Engineer","Product Analyst","Business Analyst","Product Manager","UI Designer","UX Designer","UX Researcher","Technical Writer","Technical Support Engineer","Solutions Engineer",
 "Mechanical Engineer","Mechanical Design Engineer","CAD Engineer","CAE Engineer","Manufacturing Engineer","Production Engineer","Quality Engineer","Process Engineer","Industrial Engineer","Automotive Engineer","Aerospace Engineer","Mechatronics Engineer","Robotics Engineer","Thermal Engineer","Materials Engineer","Civil Engineer","Structural Engineer","Site Engineer","Geotechnical Engineer","Transportation Engineer","Environmental Engineer","Water Resources Engineer","BIM Engineer","Survey Engineer","Construction Engineer","Electrical Engineer","Power Systems Engineer","Power Electronics Engineer","Electrical Design Engineer","Electronics Engineer","Embedded Systems Engineer","Firmware Engineer","Hardware Engineer","PCB Design Engineer","VLSI Engineer","Digital Design Engineer","Verification Engineer","Control Systems Engineer","Instrumentation Engineer","Telecommunication Engineer","RF Engineer","Signal Processing Engineer","Renewable Energy Engineer","Chemical Engineer","Bioprocess Engineer","Biomedical Engineer","Biotechnology Research Intern","Laboratory Assistant","Research Assistant","Research Intern","Research Engineer","Research Scientist","Graduate Research Assistant","Teaching Assistant","Research Fellow","Graduate Engineer Trainee","Operations Analyst","Supply Chain Analyst","Project Coordinator","Technical Program Coordinator","Management Trainee","Design Intern","Engineering Intern","Research Scholar","Student Researcher"
])]);
const key=value=>typeof value==="string"?value.trim().toLocaleLowerCase("en").replace(/\s+/g," "):"";
export function suggestRefinementRoles(query,limit=10){
 const q=key(query);
 if(!q||!Number.isInteger(limit)||limit<=0)return [];
 const starts=[],word=[],contains=[];
 for(const title of REFINEMENT_ROLE_TITLES){
  const candidate=key(title);
  if(candidate.startsWith(q))starts.push(title);
  else if(candidate.split(/[\s/-]+/).some(token=>token.startsWith(q)))word.push(title);
  else if(q.length>=3&&candidate.includes(q))contains.push(title);
 }
 return [...starts,...word,...contains].slice(0,Math.min(12,limit));
}
