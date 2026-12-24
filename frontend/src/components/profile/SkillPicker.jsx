import {useId,useRef,useState} from "react";
import {Plus,X} from "lucide-react";
import {addSkill,normalizeSkills,SKILL_LIMIT,SKILL_LENGTH,suggestSkills} from "../../utils/skillSuggestions.js";
import "./SkillPicker.css";

export default function SkillPicker({value,onChange}){
 const id=useId(),input=useRef(null);
 const [draft,setDraft]=useState(""),[open,setOpen]=useState(false),[active,setActive]=useState(-1),[message,setMessage]=useState("");
 const skills=normalizeSkills(value),matches=suggestSkills(draft,skills),expanded=open&&matches.length>0;
 function choose(label){
   const result=addSkill(skills,label);
   setMessage(result.error||"Skill added.");
   if(!result.error){onChange(result.values);setDraft("");setOpen(false);setActive(-1);input.current?.focus()}
 }
 function keyboard(e){
   if(e.key==="Escape"){setOpen(false);setActive(-1);return;}
   if(e.key==="ArrowDown"&&matches.length){e.preventDefault();setOpen(true);setActive(i=>(i+1)%matches.length);return;}
   if(e.key==="ArrowUp"&&matches.length){e.preventDefault();setOpen(true);setActive(i=>i<=0?matches.length-1:i-1);return;}
   if(e.key==="Enter"){e.preventDefault();if(draft.trim())choose(expanded&&active>=0?matches[active]:draft);}
 }
 return <div className="skill-picker space-y-2">
   <label htmlFor={id} className="block text-sm font-semibold text-slate-800">Skills you have actually practiced (optional)</label>
   <p id={id+"-help"} className="text-sm text-slate-600">Start typing to find a skill, or add your own. Select only skills you have practiced; these are self-reported, not verified.</p>
   <div className="skill-picker-tags" aria-label="Selected skills">{skills.map(skill=><span key={skill} className="skill-picker-tag">{skill}<button type="button" aria-label={"Remove "+skill} onClick={()=>{onChange(skills.filter(x=>x!==skill));setMessage("Skill removed.")}}><X size={14}/></button></span>)}</div>
   <div className="skill-picker-entry">
    <div className="skill-picker-combo">
      <input ref={input} id={id} role="combobox" aria-autocomplete="list" aria-controls={id+"-options"} aria-expanded={expanded} aria-activedescendant={expanded&&active>=0?id+"-"+active:undefined} aria-describedby={id+"-help"} value={draft} onChange={e=>{setDraft(e.target.value);setOpen(true);setActive(-1);setMessage("")}} onKeyDown={keyboard} onFocus={()=>setOpen(true)} onBlur={()=>{setOpen(false);setActive(-1)}} autoComplete="off" maxLength={SKILL_LENGTH} disabled={skills.length>=SKILL_LIMIT} placeholder="Type e.g. P, Java, AutoCAD"/>
      <ul id={id+"-options"} role="listbox" hidden={!expanded} className="skill-picker-options">{matches.map((skill,i)=><li key={skill} role="option" id={id+"-"+i} aria-selected={active===i} onMouseDown={e=>e.preventDefault()} onClick={()=>choose(skill)} className={active===i?"selected":""}>{skill}</li>)}</ul>
    </div>
    <button type="button" disabled={!draft.trim()||skills.length>=SKILL_LIMIT} onClick={()=>choose(draft)} className="skill-picker-add"><Plus size={16}/> Add skill</button>
   </div>
   <p className="text-xs text-slate-500">{skills.length}/{SKILL_LIMIT} selected · Custom skills welcome · Press Enter or Add skill before saving.</p>
   <p aria-live="polite" className="text-sm text-slate-600">{message}</p>
 </div>
}
