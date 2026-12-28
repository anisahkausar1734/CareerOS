// Additional opportunity context is browser-only. The existing review engine
// receives only one of its six supported base application types; the visible
// selected category and subtype guide questions and recommendations separately.
import {GENERAL_CONTEXT,normalizeResumeContext} from "./resumeCenterReview.js";
export const OPPORTUNITIES=Object.freeze([
 {label:GENERAL_CONTEXT,base:GENERAL_CONTEXT,subtypes:[]},
 {label:"Industry internship",base:"Industry internship",subtypes:["Software / IT","Core engineering","Industrial training","Startup internship","Government / public-sector internship","Summer / winter / semester internship","Other internship"]},
 {label:"Research internship / fellowship",base:"Research internship / fellowship",subtypes:["Academic research internship","Laboratory / R&D internship","Faculty-led project","Research fellowship","Other research opportunity"]},
 {label:"Campus placement / graduate job",base:"Campus placement / graduate job",subtypes:["Campus placement","Graduate / entry-level job","Graduate engineering trainee","Other graduate opportunity"]},
 {label:"Part-time role",base:"Part-time role",subtypes:["Part-time employment","Student assistant","Other part-time role"]},
 {label:"Other employment / freelance",base:GENERAL_CONTEXT,subtypes:["Full-time job","Experienced role","Contract / freelance","Other employment"]},
 {label:"Higher studies",base:"Higher studies",subtypes:["Postgraduate study","Doctoral program","Academic exchange","Other higher education"]},
 {label:"Scholarship / fellowship / grant",base:GENERAL_CONTEXT,subtypes:["Merit scholarship","Need-based scholarship","Academic fellowship","Research grant","Other funding"]},
 {label:"Competition / technical program",base:GENERAL_CONTEXT,subtypes:["Hackathon","Technical competition","Innovation challenge","Technical program"]},
 {label:"Student organization / leadership",base:GENERAL_CONTEXT,subtypes:["Student club","Technical team","Leadership position","Volunteering"]},
 {label:"Entrepreneurship / innovation",base:GENERAL_CONTEXT,subtypes:["Startup program","Incubator / accelerator","Prototype / innovation program","Other entrepreneurship"]},
 {label:"Professional development",base:GENERAL_CONTEXT,subtypes:["Training program","Workshop / mentorship","Certification program","Other professional development"]},
 {label:"Custom opportunity",base:GENERAL_CONTEXT,subtypes:[]}
]);
export function opportunitySelection(value,subtype=""){
 const item=OPPORTUNITIES.find(x=>x.label===value)||OPPORTUNITIES[0];
 return {...item,subtype:item.subtypes.includes(subtype)?subtype:""};
}
export const baseApplication=value=>opportunitySelection(value).base||normalizeResumeContext(value);
