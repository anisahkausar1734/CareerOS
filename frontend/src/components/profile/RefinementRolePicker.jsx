import {useEffect,useId,useRef,useState} from "react";
import {suggestRefinementRoles} from "../../utils/refinementRoleSuggestions.js";
import {suggestRefinementOrganizations} from "../../utils/refinementOrganizationSuggestions.js";
import "./SkillPicker.css";

/** A single free-text field: proposals are optional and custom titles remain intact. */
function RefinementSuggestionPicker({value,onChange,disabled=false,label,listLabel,placeholder,maxLength,suggest}){
 const id=useId(),input=useRef(null),list=useRef(null);
 const [open,setOpen]=useState(false),[active,setActive]=useState(-1);
 const matches=suggest(value),expanded=open&&matches.length>0&&!disabled;
 useEffect(()=>{const box=list.current,item=box?.children[active];if(!expanded||!item)return;if(item.offsetTop<box.scrollTop)box.scrollTop=item.offsetTop;else if(item.offsetTop+item.offsetHeight>box.scrollTop+box.clientHeight)box.scrollTop=item.offsetTop+item.offsetHeight-box.clientHeight;},[expanded,active]);
 const close=()=>{setOpen(false);setActive(-1);};
 function choose(label){onChange(label);input.current?.focus();close();}
 function key(e){
  if(e.key==="Escape"){e.preventDefault();close();return;}
  if(e.key==="ArrowDown"&&matches.length){e.preventDefault();setOpen(true);setActive(i=>(i+1)%matches.length);return;}
  if(e.key==="ArrowUp"&&matches.length){e.preventDefault();setOpen(true);setActive(i=>i<=0?matches.length-1:i-1);return;}
  if(e.key==="Enter"){e.preventDefault();if(expanded&&active>=0&&matches[active])choose(matches[active]);else close();}
  if(e.key==="Tab")close();
 }
 return <div className="resume-review-field">
  <label htmlFor={id}>{label}</label>
  <div className="skill-picker-combo refinement-role-combo">
   <input ref={input} id={id} role="combobox" aria-autocomplete="list" aria-controls={id+"-options"} aria-expanded={expanded} aria-activedescendant={expanded&&active>=0&&matches[active]?id+"-option-"+active:undefined} placeholder={placeholder} autoComplete="off" maxLength={maxLength} disabled={disabled} value={value} onChange={e=>{onChange(e.target.value);setOpen(true);setActive(-1);}} onFocus={()=>setOpen(true)} onBlur={close} onKeyDown={key}/>
   <ul ref={list} id={id+"-options"} role="listbox" aria-label={listLabel} className="skill-picker-options" hidden={!expanded}>{matches.map((title,index)=><li key={title} id={id+"-option-"+index} role="option" aria-selected={active===index} className={active===index?"selected":""} onMouseDown={e=>e.preventDefault()} onClick={()=>choose(title)}>{title}</li>)}</ul>
  </div>
 </div>;
}

export default function RefinementRolePicker(props){return <RefinementSuggestionPicker {...props} label="Target role / specialization (optional)" listLabel="Target role suggestions" placeholder="Select or type a role." maxLength={100} suggest={suggestRefinementRoles}/>;}
export function RefinementOrganizationPicker(props){return <RefinementSuggestionPicker {...props} label="Company/Organization (optional)" listLabel="Company/Organization suggestions" placeholder="Select or type a company or organization." maxLength={150} suggest={suggestRefinementOrganizations}/>;}
