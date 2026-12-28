import {useState} from "react";
import {NotebookPen,WandSparkles,Plus,X} from "lucide-react";
import {NOTE_DESTINATIONS,RESUME_NOTE_LIMIT,organizeResumeNotes,noteProposalError} from "../utils/resumeNotes.js";
const btn="resume-review-button";

/** Raw notes and suggestions are deliberately confined to this mounted editor.
 * The parent receives only a request to add the explicitly selected fields. */
export default function ResumeNotes({onApply}){
 const [notes,setNotes]=useState(""),[items,setItems]=useState([]),[selected,setSelected]=useState([]),[error,setError]=useState(""),[notice,setNotice]=useState("");
 const selectedItems=items.filter(item=>selected.includes(item.id));
 const selectedInvalid=selectedItems.some(item=>!!noteProposalError(item));
 function updateNotes(value){setNotes(value);setItems([]);setSelected([]);setError("");setNotice("");}
 function organize(){
  const result=organizeResumeNotes(notes);setItems(result.items);setSelected([]);setError(result.error);
  setNotice(result.items.length?result.items.length+" editable suggestions. Review each source statement, choose a section if needed, and select only the details you want to include.":"");
 }
 function change(id,key,value){
  setItems(old=>old.map(item=>{
   if(item.id!==id)return item;
   if(key==="destination"&&value==="SKILLS"&&item.title&&!item.detail)return {...item,destination:value,detail:item.title,title:""};
   return {...item,[key]:value};
  }));setNotice("");
 }
 function apply(){
  if(!selectedItems.length||selectedInvalid)return;
  const result=onApply(items,selected);
  setNotice(result.added+" "+(result.added===1?"note added":"notes added")+" to editable sections. "+(result.skipped?result.skipped+" duplicate or already recorded "+(result.skipped===1?"note skipped. ":"notes skipped. "):"")+(result.blocked?result.blocked+" could not be added within the draft limits. Shorten or remove an entry and retry. ":"")+"Review the new sections before saving or printing.");
  setSelected([]);
 }
 return <section className="career-panel resume-builder-card resume-builder-notes" aria-label="What would you like to include?">
  <h2 className="resume-builder-heading"><span><NotebookPen size={18} aria-hidden="true"/></span>What would you like to include?</h2>
  <p className="resume-review-muted">Drop rough notes about your real projects, internships, hackathons, certifications, coursework or other experiences. One item per line works best; use headings like Projects: or Certifications: if you know them.</p>
  <label className="resume-builder-field">Tell us about yourself (optional)<textarea value={notes} maxLength={RESUME_NOTE_LIMIT} rows={5} onChange={e=>updateNotes(e.target.value)} placeholder={"Project: Campus Tracker\nSkills: Java, SQL\nI participated in a university hackathon.\nI interned at a local company."}/></label>
  <small className="resume-review-muted">{notes.length} / {RESUME_NOTE_LIMIT} characters. Raw notes stay in this page only. The organizer uses labels and a few clear expressions, not AI interpretation. Nothing is saved or printed unless you explicitly add it to the draft.</small>
  <div className="resume-review-actions"><button type="button" className={btn+" resume-review-primary"} disabled={!notes.trim()} onClick={organize}><WandSparkles size={16} aria-hidden="true"/>Organize notes</button><button type="button" className={btn} disabled={!notes&&!items.length} onClick={()=>updateNotes("")}><X size={16} aria-hidden="true"/>Clear notes</button></div>
  {error&&<p className="resume-review-error" role="alert">{error}</p>}
  {notice&&<p className="resume-review-notice" role="status">{notice}</p>}
  {items.length>0&&<div className="resume-notes-proposals">
   <h3>Review suggested sections</h3><p className="resume-review-muted">Your exact source notes are shown so you can check the proposal. No event, employer, credential, result or identity is inferred. If a note is unclear, choose a section manually or leave it out.</p>
   {items.map((item,i)=>{
    const invalid=noteProposalError(item);
    return <fieldset key={item.id} className="resume-notes-proposal"><legend>Note {i+1}</legend>
     <p className="resume-review-muted">{item.basis}</p><blockquote className="resume-notes-source">{item.source}</blockquote>
     <label className="resume-builder-field">Destination section<select aria-label={"Destination section for note "+(i+1)} value={item.destination} onChange={e=>change(item.id,"destination",e.target.value)}><option value="">Choose a section</option>{Object.entries(NOTE_DESTINATIONS).map(([id,v])=><option key={id} value={id}>{v.heading}</option>)}</select></label>
     <label className="resume-builder-field">{item.destination==="SKILLS"?"Skill category (optional)":"Entry title (optional)"}<input value={item.title} maxLength={150} onChange={e=>change(item.id,"title",e.target.value)}/></label>
     <label className="resume-builder-field">{item.destination==="SKILLS"?"Practiced skill labels (comma-separated)":"Details (your actual words)"}<textarea value={item.detail} maxLength={500} rows={2} onChange={e=>change(item.id,"detail",e.target.value)}/></label>
     {invalid&&<small className="resume-review-muted">{invalid}</small>}
     <label className="resume-review-authority"><input type="checkbox" checked={selected.includes(item.id)} onChange={e=>setSelected(old=>e.target.checked?[...old,item.id]:old.filter(x=>x!==item.id))}/>Include this note</label>
    </fieldset>;
   })}
   <div className="resume-review-actions"><button type="button" className={btn+" resume-review-primary"} disabled={!selectedItems.length||selectedInvalid} onClick={apply}><Plus size={16} aria-hidden="true"/>Add selected notes to draft ({selectedItems.length})</button></div>
   <small className="resume-review-muted">Selected entries are added to the corresponding editable sections. Existing populated fields are not overwritten; exact duplicates are skipped.</small>
  </div>}
 </section>;
}
