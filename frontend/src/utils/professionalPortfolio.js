import {professionalRecordProjection,PROFESSIONAL_RECORD_TYPES} from "./professionalRecords.js";
import {emptyBuilderEntry,newBuilderSection,builderDraftError} from "./resumeBuilder.js";
const obj=x=>!!x&&typeof x==="object"&&!Array.isArray(x);
const exact=(x,keys)=>obj(x)&&Object.keys(x).length===keys.length&&keys.every(k=>Object.hasOwn(x,k));
const text=(v,max,multiline=false)=>typeof v==="string"&&v.length<=max&&![...v].some(c=>/\p{Cf}|\p{Cs}/u.test(c)||/\p{Cc}/u.test(c)&&!(multiline&&c==="\n"));
const safe=(value,max,multiline=false)=>{if(typeof value!=="string")return "";const v=value.replace(/\r\n?/g,"\n").trim();return text(v,max,multiline)?v:"";};
const list=(values,max=10)=>[...new Map((Array.isArray(values)?values:[]).map(v=>safe(v,80)).filter(Boolean).map(v=>[v.toLowerCase(),v])).values()].slice(0,max);
const types=Object.keys(PROFESSIONAL_RECORD_TYPES);
const projectKeys=["title","status","technologies","contribution","result"];
const recordKeys=["title","type","issuer","date"];
export const newPortfolioProject=()=>({title:"",status:"",technologies:[],contribution:"",result:""});
export const newPortfolioRecord=()=>({title:"",type:"ACHIEVEMENT",issuer:"",date:""});
export const newProfessionalPortfolio=()=>({version:1,layout:"CLASSIC",name:"",headline:"",summary:"",education:"",experience:"",skills:[],projects:[],records:[],contact:""});
export function validProfessionalPortfolio(d){
 if(!exact(d,["version","layout","name","headline","summary","education","experience","skills","projects","records","contact"])||d.version!==1||!["CLASSIC","COMPACT"].includes(d.layout)||!text(d.name,150)||!text(d.headline,150)||!text(d.summary,1000,true)||!text(d.education,300,true)||!text(d.experience,1000,true)||!text(d.contact,160)||!Array.isArray(d.skills)||d.skills.length>20||!d.skills.every(v=>text(v,80)&&v.trim())||new Set(d.skills.map(v=>v.trim().toLowerCase())).size!==d.skills.length||!Array.isArray(d.projects)||d.projects.length>8||!Array.isArray(d.records)||d.records.length>12)return false;
 return d.projects.every(p=>exact(p,projectKeys)&&text(p.title,150)&&["","IN_PROGRESS","COMPLETED"].includes(p.status)&&Array.isArray(p.technologies)&&p.technologies.length<=12&&p.technologies.every(v=>text(v,80)&&v.trim())&&text(p.contribution,500,true)&&text(p.result,500,true))&&d.records.every(r=>exact(r,recordKeys)&&text(r.title,150)&&types.includes(r.type)&&text(r.issuer,120)&&text(r.date,40));
}
export function portfolioSourceChoices(profile,projects,records){
 const education=[safe(profile?.degree,150),safe(profile?.branch,150),safe(profile?.collegeName,150),Number.isInteger(profile?.graduationYear)?"Expected graduation "+profile.graduationYear:""].filter(Boolean).join(" · ");
 const chosenProjects=[];
 for(const p of Array.isArray(projects)?projects.slice(0,100):[]){
  if(typeof p?.id!=="string"||!/^[a-zA-Z0-9._-]{1,160}$/.test(p.id)||!["IN_PROGRESS","COMPLETED"].includes(p.status)||!safe(p.projectName,150)||chosenProjects.some(x=>x.id===p.id))continue;
  chosenProjects.push({id:p.id,title:safe(p.projectName,150),status:p.status,technologies:list(p.techStack,12),contribution:safe(p.individualContribution,500,true),result:safe(p.achievements,500,true)});
 }
 const chosenRecords=(Array.isArray(records)?records:[]).map(professionalRecordProjection).filter(Boolean);
 return {profile:profile?{name:safe(profile.fullName,150),education:safe(education,300),skills:list(profile.skills,20)}:null,projects:chosenProjects,records:chosenRecords};
}
export function mergePortfolioChoices(d,choices,selection){
 if(!validProfessionalPortfolio(d)||!choices)return d;
 const next=structuredClone(d);
 if(selection.fields?.includes("name")&&!next.name)next.name=choices.profile?.name||"";
 if(selection.fields?.includes("education")&&!next.education)next.education=choices.profile?.education||"";
 if(selection.fields?.includes("skills"))next.skills=list([...next.skills,...(choices.profile?.skills||[])],20);
 for(const p of choices.projects||[]){if(!selection.projects?.includes(p.id)||next.projects.length>=8||next.projects.some(x=>x.title.trim().toLowerCase()===p.title.toLowerCase()))continue;next.projects.push({title:p.title,status:p.status,technologies:[...p.technologies],contribution:selection.includeContribution?p.contribution:"",result:selection.includeContribution?p.result:""});}
 for(const r of choices.records||[]){if(!selection.records?.includes(r.id)||next.records.length>=12||next.records.some(x=>x.title.trim().toLowerCase()===r.title.toLowerCase()&&x.issuer===r.issuer))continue;next.records.push({title:r.title,type:r.type,issuer:r.issuer,date:r.issueDate||""});}
 return validProfessionalPortfolio(next)?next:d;
}
export function addBuilderProfessionalRecords(draft,choices,selected){
 const mapping={CERTIFICATE:"CERTIFICATIONS",COURSE:"CERTIFICATIONS",WORKSHOP:"CERTIFICATIONS",ACHIEVEMENT:"ACHIEVEMENTS",AWARD:"ACHIEVEMENTS",COMPETITION:"ACHIEVEMENTS",PUBLICATION:"PUBLICATIONS",OTHER:"ACTIVITIES"};
 let next=draft;
 for(const r of Array.isArray(choices)?choices:[]){if(!r||!Array.isArray(selected)||!selected.includes(r.id)||!Object.hasOwn(mapping,r.type)||!safe(r.title,150))continue;
  const kind=mapping[r.type],existing=next.sections.find(s=>s.kind===kind),entries=existing?.entries.filter(e=>[e.title,e.subtitle,e.dates,e.location].some(v=>v.trim())||e.bullets.length)||[];
  if(entries.length>=12||entries.some(e=>e.title.trim().toLowerCase()===r.title.trim().toLowerCase()&&e.subtitle.trim()===r.issuer&&e.dates.trim()===(r.issueDate||""))||!existing&&next.sections.length>=12)continue;
  const entry={...emptyBuilderEntry(),title:r.title,subtitle:r.issuer||"",dates:r.issueDate||"",bullets:[]};
  const draftCandidate={...next,sections:existing?next.sections.map(s=>s.id===existing.id?{...s,entries:[...entries,entry]}:s):[...next.sections,{...newBuilderSection(kind),entries:[entry]}]};
  if(!builderDraftError(draftCandidate,{checkContact:false}))next=draftCandidate;
 }
 return next;
}
const escape=v=>String(v??"").replace(/&/g,"&amp;").replace(/</g,"&lt;").replace(/>/g,"&gt;").replace(/"/g,"&quot;").replace(/'/g,"&#39;");
const multiline=v=>escape(v).replace(/\n/g,"<br>");
const block=(title,content)=>content?`<section><h2>${escape(title)}</h2>${content}</section>`:"";
export function portfolioHasContent(d){return validProfessionalPortfolio(d)&&!!(d.name.trim()||d.headline.trim()||d.summary.trim()||d.education.trim()||d.experience.trim()||d.skills.length||d.projects.some(p=>p.title.trim())||d.records.some(r=>r.title.trim())||d.contact.trim());}
export function portfolioHtml(d){
 if(!portfolioHasContent(d))return null;
 const projects=d.projects.filter(p=>p.title.trim()).map(p=>`<article><h3>${escape(p.title)}</h3>${p.status?`<p class="muted">${p.status==="COMPLETED"?"Marked completed":"In progress"} · Student-reported</p>`:""}${p.technologies.length?`<p>${escape(p.technologies.join(" · "))}</p>`:""}${p.contribution?`<p><strong>My contribution:</strong> ${multiline(p.contribution)}</p>`:""}${p.result?`<p><strong>Recorded result:</strong> ${multiline(p.result)}</p>`:""}</article>`).join("");
 const records=d.records.filter(r=>r.title.trim()).map(r=>`<article><h3>${escape(r.title)}</h3><p>${escape([PROFESSIONAL_RECORD_TYPES[r.type],r.issuer,r.date].filter(Boolean).join(" · "))}</p></article>`).join("");
 const compact=d.layout==="COMPACT";
 return `<!doctype html><html lang="en"><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1"><title>Professional portfolio</title><style>body{font:16px/1.55 system-ui,sans-serif;color:#24243a;background:#faf9ff;margin:0}main{max-width:960px;margin:auto;padding:32px 18px}header{border-bottom:3px solid #7367f0;padding-bottom:16px}h1{margin:0;color:#29243d}h2{font-size:1.3rem;margin:0 0 8px;color:#5145a6}h3{margin:0}section{background:white;border:1px solid #e6e1f7;border-radius:12px;padding:${compact?"14":"22"}px;margin:16px 0;overflow-wrap:anywhere}article+article{border-top:1px solid #ece8f6;margin-top:12px;padding-top:12px}p{margin:6px 0}.muted{color:#65617c}@media print{body{background:white}main{padding:0}section{break-inside:avoid;border-radius:0}}</style><main><header>${d.name.trim()?`<h1>${escape(d.name)}</h1>`:"<h1>Professional portfolio</h1>"}${d.headline.trim()?`<p>${escape(d.headline)}</p>`:""}${d.contact.trim()?`<p class="muted">${escape(d.contact)}</p>`:""}</header>${block("Introduction",d.summary.trim()?`<p>${multiline(d.summary)}</p>`:"")}${block("Education",d.education.trim()?`<p>${multiline(d.education)}</p>`:"")}${block("Experience and other work",d.experience.trim()?`<p>${multiline(d.experience)}</p>`:"")}${block("Practiced skills",d.skills.length?`<p>${escape(d.skills.join(" · "))}</p>`:"")}${block("Projects",projects)}${block("Certificates and achievements",records)}<p class="muted">Selected self-reported professional information. Review and verify before relying on it.</p></main></html>`;
}
export function portfolioHeadline(d){
 if(!validProfessionalPortfolio(d))return "";
 return [d.education.split(" · ").slice(0,2).join(" · ").split("\n")[0],d.skills.length?"Practiced "+d.skills.slice(0,3).join(", "):""].filter(Boolean).join(" | ").slice(0,150).replace(/[\uD800-\uDBFF]$/,"");
}
