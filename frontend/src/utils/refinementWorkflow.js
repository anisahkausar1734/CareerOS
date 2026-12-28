import {organizeResumeNotes,NOTE_DESTINATIONS} from "./resumeNotes.js";
import {opportunityContext} from "./refinementOpportunity.js";
import {analyzeListing,compareEligibility} from "./resumeAnalyzer.js";
import {visibleBuilderSections} from "./resumeBuilder.js";
import {hasDraft,remainingPlaceholders,textChanges} from "./resumeRefinement.js";
import {journeyTextError} from "./journeyInputs.js";
import {subscribeAccount} from "../services/session.js";

const norm=x=>String(x||"").normalize("NFKC").trim().toLowerCase();
const escape=x=>x.replace(/[.*+?^${}()|[\]\\]/g,"\\$&");
export const mentions=(text,label)=>!!label&&new RegExp("(?<![\\p{L}\\p{N}_+#.-])"+escape(norm(label))+"(?![\\p{L}\\p{N}_+#]|[.-][\\p{L}\\p{N}])","u").test(norm(text));
const names={education:"Education",skills:"Technical Skills","technical skills":"Technical Skills",projects:"Projects",experience:"Experience",internships:"Internships",research:"Research",coursework:"Coursework",publications:"Publications",certifications:"Certifications",achievements:"Achievements",activities:"Activities",leadership:"Leadership",volunteering:"Volunteering",hackathons:"Hackathons",summary:"Summary","professional summary":"Summary",languages:"Languages","additional information":"Additional information"};
export function sectionBlocks(text){
 const blocks=[{heading:"",lines:[]}];
 for(const line of text.split("\n")){
  const key=norm(line).replace(/:$/,""),heading=Object.hasOwn(names,key)?names[key]:null;
  if(heading)blocks.push({heading,lines:[line]});else blocks.at(-1).lines.push(line);
 }
 return blocks.filter(b=>b.lines.length);
}
export function builderToText(draft){
 const c=draft.contact,lines=[c.name,c.headline,[c.email,c.phone,c.location].filter(Boolean).join(" · "),...c.links.filter(l=>l.url.trim()).map(l=>[l.label,l.url].filter(Boolean).join(": "))].filter(Boolean);
 if(draft.summary.trim())lines.push("","Summary",draft.summary);
 for(const s of visibleBuilderSections(draft)){
  lines.push("",s.title);
  for(const e of s.entries){
   lines.push([e.title,e.subtitle,e.dates,e.location].filter(Boolean).join(" · "));
   lines.push(...e.bullets.map(b=>"• "+b));
  }
 }
 return lines.join("\n");
}
export function textRequirementComparison(context,before,after,review,profile,projects=[]){
 const view={contextModel:{personal:!!profile,profile:{skills:profile?.skills||[]}}};
 const prepared=opportunityContext(context),listing=analyzeListing(review,view,prepared);
 const rows=listing.rows.map(r=>{
  const found=(text)=>r.terms.filter(t=>mentions(text,t.label)).map(t=>t.label);
  const original=found(before),current=found(after);
  const status=(terms)=>!r.terms.length||r.relation==="uncertain"||r.needsManual?"Review manually":r.relation==="OR"?(terms.length?"Alternative mentioned":"No alternative mentioned"):(terms.length===r.terms.length?"All labels mentioned":"Some or all labels not mentioned");
  return {...r,original,current,originalStatus:status(original),currentStatus:status(current),projectTerms:r.terms.filter(t=>projects.some(p=>p.subtitle&&mentions(p.subtitle,t.label))).map(t=>t.label)};
 });
 const assessable=rows.filter(r=>r.kind==="Mandatory"&&!r.needsManual&&!r.conflicting&&r.terms.length&&r.relation!=="uncertain");
 const counted=(which)=>assessable.filter(r=>r[which].length>0&&(r.relation==="OR"||r[which].length===r.terms.length)).length;
 return {rows,limited:listing.limited||prepared.classificationLimited,baseline:{found:counted("original"),total:assessable.length},current:{found:counted("current"),total:assessable.length},eligibility:compareEligibility(context.eligibility)};
}
const sectionOrder=opportunity=>/research|higher studies|scholarship/i.test(opportunity)?["Education","Research","Coursework","Publications","Projects","Technical Skills"]: /leadership|organization/i.test(opportunity)?["Leadership","Activities","Achievements","Education","Projects"]: /experienced|employment|freelance/i.test(opportunity)?["Summary","Experience","Projects","Technical Skills","Education"]:["Summary","Education","Technical Skills","Projects","Internships","Experience"];
/** Proposals contain complete expected before text; no implicit rewriting or stale application. */
export function proposals(text,{opportunity="",subtype="",profile=null,projects=[],notes="",candidateDocument="",locked=[],request="",onlySelected=false,relevantTerms=[]}={}){
 if(!hasDraft(text)||onlySelected&&/\b(?:not|never|dont|don’t|don't|without|except|leave|preserve|keep)\b/i.test(request))return [];
 const result=[],blocks=sectionBlocks(text);
 const add=(label,reason,source,after,factual=false,section="")=>{
  if(after===text||!hasDraft(after)||locked.some(h=>sectionBlocks(text).filter(b=>b.heading===h).map(b=>b.lines.join("\n")).join("\n")!==sectionBlocks(after).filter(b=>b.heading===h).map(b=>b.lines.join("\n")).join("\n")))return;
  result.push({id:label+"-"+result.length,label,reason,source,before:text,after,factual,section});
 };
 const clean=blocks.map(b=>locked.includes(b.heading)?b.lines:b.lines.map(l=>l.trimEnd())).flat().join("\n");
 if(!onlySelected||/space|format|tidy|clean/i.test(request))add("Clean trailing spacing","Removes trailing whitespace only; all wording stays.","Original text",clean);
 if(!onlySelected||/duplicate|repeat|shorten|condense/i.test(request)){
  const dedup=blocks.map(b=>{const seen=new Set();return locked.includes(b.heading)?b.lines:b.lines.filter(l=>{if(!/^\s*[•*-]\s+/.test(l))return true;const key=l.trim();if(seen.has(key))return false;seen.add(key);return true;});}).flat().join("\n");
  add("Remove exact repeated bullets","Exact repeated bullet lines within the same section only; inspect retained context.","Original text",dedup);
 }
 if(!onlySelected||/concise|shorten|wording|rewrite|bullet/i.test(request)){
  const wording=blocks.map(b=>locked.includes(b.heading)?b.lines:b.lines.map(line=>line.replace(/^(\s*[•*-]\s+)I (built|implemented|developed|created|tested|wrote|designed|documented|analyzed|analysed|maintained|reviewed|contributed|assisted|helped|participated)\b/i,(_,prefix,verb)=>prefix+verb[0].toUpperCase()+verb.slice(1)))).flat().join("\n");
  add("Make first-person action bullets concise","Removes only an explicit first-person pronoun before a recognized action while preserving the action, contribution and remaining words.","Original text",wording);
 }
 if(!locked.length&&(!onlySelected||/reorder|order|prioriti[sz]e|move/i.test(request))){
  const order=sectionOrder(opportunity+" "+subtype);
  const positions=blocks.map((b,i)=>order.includes(b.heading)?i:-1).filter(i=>i>=0);
  const sorted=positions.map(i=>blocks[i]).sort((a,b)=>order.indexOf(a.heading)-order.indexOf(b.heading));
  const moved=[...blocks];positions.forEach((pos,i)=>moved[pos]=sorted[i]);
  add("Prioritize opportunity-relevant sections","Moves whole recognized sections only. No unrelated content is deleted; check actual submission instructions.","Opportunity category + original headings",moved.map(b=>b.lines.join("\n")).join("\n"));
 }
 const append=(heading,content)=>text.trimEnd()+"\n\n"+heading+"\n"+content;
 if(profile&&!locked.includes("Technical Skills")&&(!onlySelected||/skill|profile/i.test(request))){
  const missing=(Array.isArray(profile.skills)?profile.skills:[]).filter(s=>typeof s==="string"&&s.length<=80&&!journeyTextError(s,{max:80})&&!mentions(text,s)).sort((a,b)=>Number(relevantTerms.some(t=>norm(t)===norm(b)))-Number(relevantTerms.some(t=>norm(t)===norm(a)))).slice(0,8);
  for(const s of missing)add("Consider recorded skill: "+s,(relevantTerms.some(t=>norm(t)===norm(s))?"This recorded skill matches an entered listing label. ":"No specific listing match established. ")+"Confirm you actually practiced it and it belongs in this version. No proficiency inferred.","Selected CareerOS skill record",append("Technical Skills","• "+s),true,"Technical Skills");
 }
 if(!locked.includes("Projects")&&(!onlySelected||/project/i.test(request)))for(const p of projects.slice(0,8)){
  if(!p.title||mentions(text,p.title))continue;
  add("Consider project: "+p.title,"Confirm contribution, technologies and outcomes before adding; only recorded wording is used.","Selected saved project",append("Projects",[p.title,p.subtitle,...p.bullets.map(b=>"• "+b)].filter(Boolean).join("\n")),true,"Projects");
 }
 if(!onlySelected||/skill|project|experience|internship|certificate|certification|research|achievement|candidate|fact|information/i.test(request)){
  for(const [raw,source] of [[notes,"Candidate Information (user supplied)"],[candidateDocument,"Supporting candidate document (user supplied)"]]){
   const organized=organizeResumeNotes(raw||"");
   for(const item of organized.items.filter(v=>v.destination).slice(0,8)){
    const destination=NOTE_DESTINATIONS[item.destination],heading=item.destination==="SKILLS"?"Technical Skills":destination?.heading,exact=item.title||item.detail;
    if(!heading||!exact||locked.includes(heading)||mentions(text,exact))continue;
    add("Consider "+heading.toLowerCase()+": "+exact.slice(0,60),"Review this exact source statement and confirm it describes an actual applicant qualification; no new claim inferred.",source,append(heading,"• "+exact),true,heading);
   }
  }
 }
 return result.slice(0,16);
}
export function applyProposal(current,proposal,confirmed=false){
 if(!proposal||current!==proposal.before||proposal.factual&&!confirmed||!hasDraft(proposal.after))return null;
 return proposal.after;
}
export function checklist(text,submission=""){
 const issues=[];
 if(!hasDraft(text))issues.push("Enter valid Resume text.");
 if(remainingPlaceholders(text).length||/\[(?:insert|your |add |describe|feature|specific|result|technology|what)\b[^\]\n]*\]/i.test(text))issues.push("Replace unfinished template placeholders.");
 const warnings=[];
 if(!sectionBlocks(text).some(b=>b.heading))warnings.push("Check headings and reading order; no standard section heading was recognized.");
 if(submission.trim())warnings.push("Check the supplied submission instructions against the actual printed file.");
 return {issues,warnings};
}
export const compareDrafts=textChanges;
let handoff=null;
subscribeAccount(()=>{handoff=null;});
export function offerRefinement(account,payload){handoff={account,payload};}
export function peekRefinement(account){return handoff?.account===account?handoff.payload:null;}
export function takeRefinement(account){const item=handoff;handoff=null;return item?.account===account?item.payload:null;}
