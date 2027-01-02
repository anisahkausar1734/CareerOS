import {emailError,nameError,phoneError,httpsUrlError,labelError} from "./inputValidation.js";
import {normalizeSkills} from "./skillSuggestions.js";

export const BUILDER_ENDPOINT="/api/resume-builder/draft";
export const BUILDER_TEMPLATES=Object.freeze({CLASSIC_ACADEMIC:"Classic Academic",MODERN:"Modern",MINIMAL:"Minimal"});
export const BUILDER_PURPOSES=Object.freeze({GENERAL:"General Resume",INDUSTRY_INTERNSHIP:"Industry internship",RESEARCH_INTERNSHIP:"Research internship",PART_TIME:"Part-time opportunity",GRADUATE_JOB:"Graduate job",CAMPUS_PLACEMENT:"Campus placement",HIGHER_STUDIES:"Higher studies"});
export const BUILDER_KINDS=Object.freeze({EDUCATION:"Education",SKILLS:"Skills",PROJECTS:"Projects",EXPERIENCE:"Experience",RESEARCH:"Research",CERTIFICATIONS:"Certifications",ACHIEVEMENTS:"Achievements",COURSEWORK:"Coursework",ACTIVITIES:"Activities",PUBLICATIONS:"Publications",LANGUAGES:"Languages",CUSTOM:"Additional information"});
export const BUILDER_LIMITS=Object.freeze({sections:12,entries:12,bullets:8,links:4,text:24000});
const own=(obj,key)=>Object.hasOwn(obj||{},key);
const obj=x=>x&&typeof x==="object"&&!Array.isArray(x);
const idPattern=/^[a-zA-Z0-9_-]{1,64}$/;
let sequence=0;
export function builderId(){
 try{return crypto.randomUUID();}catch{return "entry-"+Date.now().toString(36)+"-"+(++sequence).toString(36);}
}
export const emptyBuilderEntry=()=>({id:builderId(),title:"",subtitle:"",dates:"",location:"",bullets:[]});
export function newBuilderSection(kind){
 return {id:builderId(),kind,title:BUILDER_KINDS[kind]||"Additional information",hidden:false,entries:[emptyBuilderEntry()]};
}
export function newResumeDraft(){
 return {title:"My Resume",template:"CLASSIC_ACADEMIC",purpose:"GENERAL",targetRole:"",
  contact:{name:"",email:"",phone:"",location:"",headline:"",links:[]},summary:"",
  sections:["EDUCATION","SKILLS","PROJECTS"].map(newBuilderSection)};
}
const textIssue=(value,max,multiline=false)=>typeof value!=="string"||value.length>max||/[\p{Cf}\p{Cs}]/u.test(value)||[...value].some(c=>/\p{Cc}/u.test(c)&&!(multiline&&c==="\n"));
const keysOnly=(value,keys)=>obj(value)&&Object.keys(value).every(k=>keys.includes(k))&&keys.every(k=>own(value,k));
export function draftTextCount(draft){
 let count=0;function visit(value){if(typeof value==="string")count+=value.length;else if(Array.isArray(value))value.forEach(visit);else if(obj(value))Object.values(value).forEach(visit);}visit(draft);return count;
}
/** Authoritative backend validates again; no rich HTML or unsupported field is stored. */
export function builderDraftError(draft,{checkContact=true}={}){
 if(!keysOnly(draft,["title","template","purpose","targetRole","contact","summary","sections"]))return "Invalid draft structure.";
 if(textIssue(draft.title,80)||!own(BUILDER_TEMPLATES,draft.template)||!own(BUILDER_PURPOSES,draft.purpose)||textIssue(draft.targetRole,80)||textIssue(draft.summary,1200,true))return "Check the title, purpose, role and summary limits.";
 const c=draft.contact;
 if(!keysOnly(c,["name","email","phone","location","headline","links"])||textIssue(c.name,150)||textIssue(c.email,150)||textIssue(c.phone,40)||textIssue(c.location,120)||textIssue(c.headline,120)||!Array.isArray(c.links)||c.links.length>4)return "Check contact details and link limits.";
 if(checkContact){
  if([draft.title,draft.targetRole,c.location,c.headline].some(v=>labelError(v)))return "Use meaningful labels for title, target role, location and headline.";
  const err=nameError(c.name,{required:false,max:150})||(c.email.trim()?emailError(c.email):"")||phoneError(c.phone);if(err)return err;
 }
 for(const l of c.links){
  if(!keysOnly(l,["label","url"])||textIssue(l.label,40)||textIssue(l.url,300))return "Check contact link limits.";
  if(checkContact&&labelError(l.label))return "Use a meaningful contact-link label.";
  if(checkContact&&l.url.trim()&&httpsUrlError(l.url,{max:300}))return "Use a valid HTTPS contact link, or leave it blank.";
 }
 if(!Array.isArray(draft.sections)||draft.sections.length>12)return "Use at most twelve sections.";
 const sectionIds=new Set(),entryIds=new Set();
 for(const section of draft.sections){
  if(!keysOnly(section,["id","kind","title","hidden","entries"])||!idPattern.test(section.id)||sectionIds.has(section.id)||!own(BUILDER_KINDS,section.kind)||textIssue(section.title,80)||typeof section.hidden!=="boolean"||!Array.isArray(section.entries)||section.entries.length>12)return "Check section fields, unique IDs and the twelve-entry limit.";
  if(checkContact&&labelError(section.title))return "Use a meaningful section title.";
  sectionIds.add(section.id);
  for(const e of section.entries){
   if(!keysOnly(e,["id","title","subtitle","dates","location","bullets"])||!idPattern.test(e.id)||entryIds.has(e.id)||textIssue(e.title,150)||textIssue(e.subtitle,150)||textIssue(e.dates,80)||textIssue(e.location,120)||!Array.isArray(e.bullets)||e.bullets.length>8||e.bullets.some(b=>textIssue(b,500,true)))return "Check entry fields and the eight-bullet limit.";
   if(checkContact&&[e.title,e.subtitle,e.location].some(v=>labelError(v)))return "Use meaningful entry titles, subtitles and locations.";
   entryIds.add(e.id);
  }
 }
 if(draftTextCount(draft)>BUILDER_LIMITS.text||new TextEncoder().encode(JSON.stringify(draft)).length>120000)return "This draft is too large. Shorten or remove some entries.";
 return "";
}
const uuid=/^[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/;
export function builderEnvelope(raw){
 if(!obj(raw))return null;
 if(raw.draftId===null&&raw.revision===0&&raw.draft===null)return {draftId:null,revision:0,draft:null,updatedAt:null};
 if(typeof raw.draftId!=="string"||!uuid.test(raw.draftId)||!Number.isInteger(raw.revision)||raw.revision<1||!obj(raw.draft))return null;
 // Safe compatibility for optional headline/hide in earlier saved drafts.
 const draft={...raw.draft,contact:{...raw.draft.contact,headline:raw.draft.contact?.headline??""},sections:Array.isArray(raw.draft.sections)?raw.draft.sections.map(s=>({...s,hidden:s.hidden??false})):raw.draft.sections};
 if(builderDraftError(draft,{checkContact:false}))return null;
 return {draftId:raw.draftId,revision:raw.revision,draft,updatedAt:typeof raw.updatedAt==="string"?raw.updatedAt:null};
}
const bounded=(value,max)=>typeof value==="string"&&!textIssue(value,max)?value.trim():"";
const boundedMultiline=(value,max)=>{const normalized=typeof value==="string"?value.replace(/\r\n?/g,"\n"):"";return !textIssue(normalized,max,true)?normalized.trim():"";};
const nonemptyEntry=e=>[e?.title,e?.subtitle,e?.dates,e?.location,...(Array.isArray(e?.bullets)?e.bullets:[])].some(x=>typeof x==="string"&&x.trim());
export function visibleBuilderSections(draft){
 return (draft?.sections||[]).filter(s=>!s.hidden).map(s=>({...s,entries:s.entries.filter(nonemptyEntry).map(e=>({...e,bullets:e.bullets.filter(b=>b.trim())}))})).filter(s=>s.entries.length);
}
export function moveBuilderItem(items,index,direction){
 const next=index+direction;if(index<0||index>=items.length||next<0||next>=items.length)return items;
 const result=[...items];[result[index],result[next]]=[result[next],result[index]];return result;
}
/** Explicit import fills empty fields only; student IDs and unrelated records are never copied. */
export function mergeBuilderProfile(draft,profile,groups=["contact","education","skills","goal"]){
 if(!obj(profile))return draft;
 const c=draft.contact,contact={...c,name:c.name||(groups.includes("contact")?bounded(profile.fullName,150):""),email:c.email||(groups.includes("contact")?bounded(profile.email,150):""),phone:c.phone||(groups.includes("phone")?bounded(profile.phoneNumber,32):"")};
 const role=draft.targetRole||(groups.includes("goal")&&!profile.exploring?bounded(profile.dreamRole,80):"");
 let sections=[...draft.sections];
 function update(kind,entries){
  if(!entries.length)return;
  const index=sections.findIndex(x=>x.kind===kind);
  if(index<0&&sections.length<12)sections.push({...newBuilderSection(kind),entries});
  else if(index>=0&&!sections[index].entries.some(nonemptyEntry))sections[index]={...sections[index],entries};
 }
 const college=bounded(profile.collegeName,150),degree=[bounded(profile.degree,100),bounded(profile.branch,80)].filter(Boolean).join(" · ");
 const year=Number.isInteger(profile.graduationYear)&&profile.graduationYear>=1900&&profile.graduationYear<=2100?String(profile.graduationYear):"";
 if(groups.includes("education")&&(college||degree||year))update("EDUCATION",[{...emptyBuilderEntry(),title:bounded(degree,150),subtitle:college,dates:year?"Graduation year: "+year:""}]);
 const skills=normalizeSkills(profile.skills).filter(s=>!textIssue(s,80));
 if(groups.includes("skills")&&skills.length){const groups=[];for(let i=0;i<skills.length;i+=8)groups.push({...emptyBuilderEntry(),title:skills.length<=8?"Practiced skills":"Practiced skills "+(i/8+1),bullets:skills.slice(i,i+8)});update("SKILLS",groups.slice(0,12));}
 return {...draft,contact,targetRole:role,sections};
}
/** Only chosen self-reported project fields; no external URLs, analysis grades or inferred facts. */
export function builderProjectChoices(raw){
 if(!Array.isArray(raw))return [];
 return raw.filter(p=>obj(p)&&typeof p.id==="string"&&idPattern.test(p.id)&&["IN_PROGRESS","COMPLETED"].includes(p.status)&&bounded(p.projectName,150)).slice(0,50).map(p=>({id:p.id,title:bounded(p.projectName,150),subtitle:bounded(normalizeSkills(p.techStack,12).join(", "),150),bullets:[boundedMultiline(p.individualContribution,500),boundedMultiline(p.achievements,500)].filter(Boolean)}));
}
export function addBuilderProjects(draft,choices,selected){
 const existing=draft.sections.find(s=>s.kind==="PROJECTS"),entries=existing?.entries.filter(nonemptyEntry)||[],titles=new Set(entries.map(e=>e.title.trim().toLowerCase()).filter(Boolean));
 const next=[...entries];for(const p of choices){if(!selected.includes(p.id)||next.length>=12||titles.has(p.title.toLowerCase()))continue;next.push({...emptyBuilderEntry(),title:p.title,subtitle:p.subtitle,bullets:p.bullets});titles.add(p.title.toLowerCase());}
 if(next.length===entries.length)return draft;
 if(existing)return {...draft,sections:draft.sections.map(s=>s.id===existing.id?{...s,entries:next}:s)};
 if(draft.sections.length>=12)return draft;
 return {...draft,sections:[...draft.sections,{...newBuilderSection("PROJECTS"),entries:next}]};
}
export function builderGuidance(purpose,stage=""){
 const beginner=/^(?:1|1st|first|2|2nd|second)\b/i.test(stage),final=/^(?:4|4th|fourth|final)\b/i.test(stage);
 const stageText=beginner?"Coursework and small projects count as useful starting evidence; experience is optional.":final?"Prioritize relevant individual contributions and results you can substantiate; do not invent metrics.":"Use real coursework, projects, skills or experience wherever relevant.";
 const purposeText={INDUSTRY_INTERNSHIP:"Show a practiced role-relevant skill and one real project or task.",RESEARCH_INTERNSHIP:"Describe the actual question, method, result or limitation; publications are optional.",PART_TIME:"Highlight transferable tasks and confirm the actual position's availability requirements.",GRADUATE_JOB:"Use concise relevant technical and contribution evidence.",CAMPUS_PLACEMENT:"Highlight relevant skills and work; verify the actual placement instructions.",HIGHER_STUDIES:"Emphasize accurate academic details, research/coursework and actual program requirements."}[purpose]||"Begin with accurate education, practiced skills and a real contribution if you have one.";
 return purposeText+" "+stageText;
}
export function builderHasContent(draft){return !!(draft.contact.name.trim()||draft.contact.email.trim()||draft.contact.phone.trim()||draft.contact.headline.trim()||draft.summary.trim()||visibleBuilderSections(draft).length);}
export function builderReferenceError(file){
 const types=["application/pdf","image/png","image/jpeg"];
 return !file||!types.includes(file.type)?"Choose a PDF, PNG or JPEG reference.":!Number.isInteger(file.size)||file.size<=0||file.size>5*1024*1024?"Choose a nonempty reference no larger than 5 MB.":"";
}

/** Local, exact recognized listing words only; never inferred requirements. */
export function builderListingComparison(listing,draft,catalog){
 if(typeof listing!=="string"||listing.length>1500||!listing.trim()||!Array.isArray(catalog))return [];
 const text=listing.normalize("NFKC").toLowerCase(),recorded=new Set(draft.sections.filter(s=>s.kind==="SKILLS").flatMap(s=>s.entries.flatMap(e=>e.bullets)).map(x=>x.trim().toLowerCase()));
 return catalog.filter(t=>typeof t==="string"&&t.length>=2&&!["go","r","c"].includes(t.toLowerCase())).filter(t=>{
  const key=t.toLowerCase().replace(/[.*+?^$${}()|[\]\\]/g,"\\$&");
  return new RegExp("(?<![\\p{L}\\p{N}_+#])"+key+"(?![\\p{L}\\p{N}_+#])","u").test(text);
 }).slice(0,12).map(term=>({term,recorded:recorded.has(term.toLowerCase())}));
}
export function builderReviewWarnings(draft){
 const sections=visibleBuilderSections(draft),notes=[],bullets=sections.filter(s=>s.kind!=="SKILLS").flatMap(s=>s.entries.flatMap(e=>e.bullets)).map(b=>b.trim().toLowerCase()).filter(Boolean);
 if(!draft.contact.name.trim())notes.push("Add your name before sharing, unless this is a deliberately anonymous draft.");
 if(!draft.contact.email.trim()&&!draft.contact.phone.trim()&&!draft.contact.links.some(l=>l.url.trim()))notes.push("Check whether the actual opportunity needs a professional contact channel.");
 if(new Set(bullets).size<bullets.length)notes.push("Some visible bullet text is repeated exactly. Check whether the repetition is intentional.");
 if(sections.some(s=>s.kind==="EDUCATION"&&s.entries.some(e=>e.title.trim()&&!e.dates.trim())))notes.push("An education entry has no dates; verify whether accurate dates are useful.");
 if(sections.some(s=>["PROJECTS","EXPERIENCE","RESEARCH"].includes(s.kind)&&s.entries.some(e=>e.title.trim()&&!e.bullets.length)))notes.push("A project, research or experience entry has no detail bullets. Explain your own real contribution if you have one.");
 return notes;
}

export async function builderReferenceMagicError(file){
 const invalid=builderReferenceError(file);if(invalid)return invalid;
 try{const bytes=new Uint8Array(await file.slice(0,8).arrayBuffer()),expected=file.type==="application/pdf"?[37,80,68,70,45]:file.type==="image/png"?[137,80,78,71,13,10,26,10]:[255,216,255];
  return bytes.length>=expected.length&&expected.every((b,i)=>bytes[i]===b)?"":"The selected reference does not match its file format.";
 }catch{return "Could not read the reference. Choose it again.";}
}
