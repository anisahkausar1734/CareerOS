import {builderDraftError,BUILDER_LIMITS,emptyBuilderEntry,newBuilderSection} from "./resumeBuilder.js";

export const RESUME_NOTE_LIMIT=4000;
const MAX_PROPOSALS=32;
const MAX_DETAIL=500;
export const NOTE_DESTINATIONS=Object.freeze({
 PROJECTS:{kind:"PROJECTS",heading:"Projects"},SKILLS:{kind:"SKILLS",heading:"Skills"},
 EDUCATION:{kind:"EDUCATION",heading:"Education"},INTERNSHIPS:{kind:"EXPERIENCE",heading:"Internships"},
 EXPERIENCE:{kind:"EXPERIENCE",heading:"Experience"},HACKATHONS:{kind:"ACTIVITIES",heading:"Hackathons"},
 CERTIFICATIONS:{kind:"CERTIFICATIONS",heading:"Certifications"},COURSEWORK:{kind:"COURSEWORK",heading:"Coursework"},
 ACHIEVEMENTS:{kind:"ACHIEVEMENTS",heading:"Achievements"},RESEARCH:{kind:"RESEARCH",heading:"Research"},
 ACTIVITIES:{kind:"ACTIVITIES",heading:"Activities"},PUBLICATIONS:{kind:"PUBLICATIONS",heading:"Publications"},
 LANGUAGES:{kind:"LANGUAGES",heading:"Languages"},CUSTOM:{kind:"CUSTOM",heading:"Additional information"}
});
const headings={
 project:"PROJECTS",projects:"PROJECTS",skill:"SKILLS",skills:"SKILLS","technical skills":"SKILLS","practiced skills":"SKILLS",
 education:"EDUCATION",qualification:"EDUCATION",qualifications:"EDUCATION",
 internship:"INTERNSHIPS",internships:"INTERNSHIPS","work experience":"EXPERIENCE",experience:"EXPERIENCE",employment:"EXPERIENCE","part-time work":"EXPERIENCE",
 hackathon:"HACKATHONS",hackathons:"HACKATHONS",competition:"ACTIVITIES",competitions:"ACTIVITIES",
 certification:"CERTIFICATIONS",certifications:"CERTIFICATIONS",certificate:"CERTIFICATIONS",certificates:"CERTIFICATIONS",
 course:"COURSEWORK",courses:"COURSEWORK",coursework:"COURSEWORK","relevant coursework":"COURSEWORK",training:"COURSEWORK",
 award:"ACHIEVEMENTS",awards:"ACHIEVEMENTS",achievement:"ACHIEVEMENTS",achievements:"ACHIEVEMENTS",honors:"ACHIEVEMENTS",honours:"ACHIEVEMENTS",
 research:"RESEARCH",thesis:"RESEARCH",activities:"ACTIVITIES",activity:"ACTIVITIES",leadership:"ACTIVITIES",volunteering:"ACTIVITIES",volunteer:"ACTIVITIES",
 publications:"PUBLICATIONS",publication:"PUBLICATIONS",presentations:"PUBLICATIONS",languages:"LANGUAGES","additional information":"CUSTOM",other:"CUSTOM"
};
const key=value=>value.normalize("NFKC").trim().toLowerCase().replace(/\s+/gu," ");
const validDestination=value=>typeof value==="string"&&Object.hasOwn(NOTE_DESTINATIONS,value);
const knownHeading=value=>Object.hasOwn(headings,key(value))?headings[key(value)]:null;
function safeText(value,max){
 return typeof value==="string"&&value.length<=max&&!/[\p{Cf}\p{Cs}\p{Cc}]/u.test(value);
}
/** Only unambiguous explicit wording, never interpret intention, qualifications or outcomes.
 * The complete source statement becomes editable details, not a generated title/claim. */
const uncertain=value=>/\b(?:not|never|no|without|hope|want|wish|plan|planning|might|may|could|would|will|if|interested|trying|considering|thinking|aspiring|aim|need|yet|haven't|havent|didn't|didnt|don't|dont|won't|wont|someone|friend|classmate|teammate)\b/u.test(key(value));
function classifyStatement(value){
 const s=key(value).replace(/[.!?]+$/g,"");
 if(uncertain(s))return null;
 // Only recognize one clear class. Mixed sentences stay undecided.
 const matches=[];
 if(/^(?:i\s+)?(?:participated in|took part in|attended|competed in)\s+.{2,}\bhackathon\b/u.test(s)||/^(?:i\s+)?(?:participated in|took part in|attended|competed in)\s+(?:a |the )?hackathon(?:\s|$)/u.test(s))matches.push("HACKATHONS");
 if(/^(?:i\s+)?(?:interned at|completed (?:an?|my) internship (?:at|with)|worked as (?:an?|a) intern (?:at|with))\s+\S.{1,}/u.test(s))matches.push("INTERNSHIPS");
 if(/^(?:i\s+)?(?:earned|received|obtained|completed)\s+.{1,}\b(?:certification|certificate)\b/u.test(s))matches.push("CERTIFICATIONS");
 if(/^(?:i\s+)?(?:completed|studied|took)\s+.{1,}\b(?:course|coursework|training)\b/u.test(s)||/^(?:i\s+)?completed\s+(?:an?|the)\s+(?:course|training)\s+.{1,}/u.test(s))matches.push("COURSEWORK");
 if(/^(?:i\s+)?(?:built|developed|created|implemented)\s+.{1,}\bproject\b/u.test(s))matches.push("PROJECTS");
 if(/^(?:i\s+)?(?:won|received|earned)\s+.{1,}\b(?:award|prize|medal)\b/u.test(s))matches.push("ACHIEVEMENTS");
 if(/^(?:i\s+)?(?:volunteered (?:at|with|for)|served as)\s+\S.{1,}/u.test(s))matches.push("ACTIVITIES");
 if(/\b(?:and then|also|as well as|and (?:completed|earned|received|interned|built|developed|participated|won|volunteered))\b/u.test(s)||matches.length!==1)return null;
 return matches[0];
}
function proposal(id,source,content,destination,basis){
 const skills=destination==="SKILLS";
 // Only clearly labelled short content becomes a proposed title. Natural
 // statements remain verbatim detail, never extract invented employer/credential.
 const title=!skills&&basis==="Labelled note"&&content.length<=150&&!/[.!?]$/.test(content)?content:"";
 return {id,source,destination:destination||"",title,detail:title?"":content,basis};
}
/** One line at a time. Known section labels carry to following lines until a
 * blank or another heading; unfamiliar lines stay editable and unassigned. */
export function organizeResumeNotes(notes){
 if(typeof notes!=="string"||notes.length>RESUME_NOTE_LIMIT)return {items:[],error:"Use up to 4,000 characters of notes."};
 const normalized=notes.replace(/\r\n?/g,"\n");
 if(/[\p{Cf}\p{Cs}]/u.test(normalized)||[...normalized].some(c=>/\p{Cc}/u.test(c)&&c!=="\n"&&c!=="\t"))return {items:[],error:"Remove unsupported control characters from the notes."};
 const items=[];let group=null;
 for(const raw of normalized.split("\n")){
  if(!raw.trim()){group=null;continue;}
  const source=raw.trim(),line=source.replace(/^[-*•]\s+/u,"").replace(/^\d+[.)]\s+/u,"").replace(/\t/g," ").trim();
  if(!line)continue;
  const labelled=line.match(/^([^:]{1,45}):\s*(.*)$/u),explicit=labelled?knownHeading(labelled[1]):knownHeading(line);
  let content=line,destination=null,basis="Choose the appropriate section";
  if(explicit){
   group=explicit;
   if(!labelled||!labelled[2].trim())continue;
   content=labelled[2].trim();destination=explicit;basis="Labelled note";
  }else if(labelled){
   // Unknown label starts a new ambiguous note; do not misapply prior heading.
   group=null;
  }else{
   // An explicit natural statement can start a new category even directly
   // after a labelled line; don't classify a clear internship as a project.
   const natural=classifyStatement(line);
   if(natural){destination=natural;basis="Suggested from explicit wording";if(group!==natural)group=null;}
   else if(group){destination=group;basis="Labelled note";}
  }
  if(destination&&uncertain(content)){destination=null;basis="Review uncertain or planned wording; choose a section if appropriate.";}
  if(content.length>MAX_DETAIL)return {items:[],error:"One note is longer than 500 characters. Split it into shorter lines so nothing is cut off."};
  items.push(proposal("note-"+items.length,source,content,destination,basis));
  if(items.length>MAX_PROPOSALS)return {items:[],error:"Organize up to 32 notes at once. Use shorter batches so you can review each suggestion."};
 }
 return {items,error:items.length?"":"Add a detail below a known heading, or write one note per line."};
}
function splitSkills(detail){
 return detail.split(/[,;\n]/u).map(x=>x.trim()).filter(Boolean);
}
export function noteProposalError(item){
 if(!item||!validDestination(item.destination))return "Choose a section.";
 if(!safeText(item.title,150)||!safeText(item.detail,MAX_DETAIL))return "Use valid text, with a title up to 150 and details up to 500 characters.";
 if(item.destination==="SKILLS"){
  const labels=splitSkills(item.detail||item.title);
  if(!labels.length||labels.length>8||labels.some(x=>!safeText(x,80)||uncertain(x)||/\b(?:learning|studying|watching|heard of)\b/u.test(key(x))))return "Enter up to eight comma-separated skill labels, each up to 80 characters.";
 }else if(!item.title.trim()&&!item.detail.trim())return "Enter an actual title or detail.";
 return "";
}
const populated=e=>Boolean(e.title.trim()||e.subtitle.trim()||e.dates.trim()||e.location.trim()||e.bullets.some(v=>v.trim()));
function sameEntry(section,entry,matchTitle=true){
 return section.entries.some(existing=>{
  const eTitle=key(existing.title),candidate=key(entry.title);
  const existingLines=[existing.title,existing.subtitle,...existing.bullets].filter(v=>v.trim()).map(key);
  const newLines=[entry.title,...entry.bullets].filter(v=>v.trim()).map(key);
  return (matchTitle&&!!candidate&&!!eTitle&&candidate===eTitle)||
   (!!newLines.length&&newLines.every(v=>existingLines.includes(v)));
 });
}
/** Purely local bounded addition. Existing populated entries are never mutated.
 * Duplicate exact content/skill labels are skipped; no hidden section gets new
 * content. Only selected already-edited fields, not source note or rationale, enter draft. */
export function applyResumeNotes(draft,items,selectedIds){
 let current=draft,added=0,skipped=0,blocked=0;
 const selected=new Set(selectedIds);
 const handled=new Set();
 for(const item of items){
  if(!selected.has(item.id)||handled.has(item.id))continue;
  handled.add(item.id);
  if(noteProposalError(item)){blocked++;continue;}
  const destination=NOTE_DESTINATIONS[item.destination],kind=destination.kind;
  const title=item.title.trim(),detail=item.detail.trim();
  const related=current.sections.filter(s=>s.kind===kind);
  let entry={...emptyBuilderEntry(),title,bullets:detail?[detail]:[]};
  if(kind==="SKILLS"){
   const existing=new Set(related.flatMap(s=>s.entries.flatMap(e=>e.bullets)).map(key));
   const unique=splitSkills(detail||title).filter((x,i,list)=>list.findIndex(other=>key(other)===key(x))===i&&!existing.has(key(x)));
   if(!unique.length){skipped++;continue;}
   entry={...emptyBuilderEntry(),title:detail&&title?title:"Practiced skills",bullets:unique};
  }else if(related.some(s=>sameEntry(s,entry))||current.sections.some(s=>sameEntry(s,entry,false))){skipped++;continue;}
  let chosen=current.sections.find(s=>!s.hidden&&s.kind===kind&&key(s.title)===key(destination.heading));
  if(!chosen&&["PROJECTS","SKILLS","EDUCATION","EXPERIENCE","CERTIFICATIONS","COURSEWORK","ACHIEVEMENTS","RESEARCH","ACTIVITIES","PUBLICATIONS","LANGUAGES","CUSTOM"].includes(item.destination)){
   // Existing customized visible section of same broad type is preferred.
   chosen=current.sections.find(s=>!s.hidden&&s.kind===kind);
  }
  let sections;
  if(chosen){
   const empty=chosen.entries.find(e=>!populated(e));
   if(!empty&&chosen.entries.length>=BUILDER_LIMITS.entries){blocked++;continue;}
   const entries=empty?chosen.entries.map(e=>e.id===empty.id?{...entry,id:e.id}:e):[...chosen.entries,entry];
   sections=current.sections.map(s=>s.id===chosen.id?{...s,entries}:s);
  }else{
   if(current.sections.length>=BUILDER_LIMITS.sections){blocked++;continue;}
   sections=[...current.sections,{...newBuilderSection(kind),title:destination.heading,entries:[entry]}];
  }
  const next={...current,sections};
  if(builderDraftError(next,{checkContact:false})){blocked++;continue;}
  current=next;added++;
 }
 return {draft:current,added,skipped,blocked};
}
