import {useEffect,useId,useRef,useState} from "react";
import {ChevronDown,Compass,FileSearch,Info} from "lucide-react";
import "../../styles/opportunityInput.css";
const MODES=[["explore","Explore Opportunities",Compass],["manual","Analyze an Opportunity",FileSearch]];
export function ModeTabs({mode,onChange}){
 const refs=useRef([]);
 return <nav className="opportunity-tabs" aria-label="Opportunity discovery"><div className="career-feature-tabs" role="tablist" aria-label="Opportunity modes">{MODES.map(([id,label,Icon],i)=><button key={id} type="button" id={"opp-tab-"+id} role="tab" aria-selected={mode===id} aria-controls={id==="manual"?"opp-panel-manual":"opp-panel-search"} tabIndex={mode===id?0:-1} ref={el=>{refs.current[i]=el;}} onClick={()=>onChange(id)} onKeyDown={e=>{let j;if(e.key==="ArrowRight")j=(i+1)%MODES.length;else if(e.key==="ArrowLeft")j=(i+MODES.length-1)%MODES.length;else if(e.key==="Home")j=0;else if(e.key==="End")j=MODES.length-1;else return;e.preventDefault();onChange(MODES[j][0]);refs.current[j]?.focus();}}><Icon size={17} aria-hidden="true"/><span>{label}</span></button>)}</div></nav>
}
export function Information({label,children,icon:Icon=Info,text=false}){
 return <details className="opportunity-info"><summary aria-label={label} title={label}><Icon size={15} aria-hidden="true"/>{text&&<span>{label}</span>}</summary><div className="opportunity-info-popover" role="note">{children}</div></details>
}
/** Input is editable, but only a catalog label or a recognized exact alias can
 * become a provider parameter. Selection is deliberate and never submits. */
export function CatalogPicker({label,value,onChange,choices,suggestions,placeholder,issue,disabled=false,displayOption=label=>label,maxLength=100}){
 const id=useId(),input=useRef(null),list=useRef(null),[open,setOpen]=useState(false),[active,setActive]=useState(-1);
 const options=suggestions(value,choices),expanded=open&&options.length>0&&!disabled;
 useEffect(()=>{const box=list.current,item=box?.children[active];if(!expanded||!item)return;if(item.offsetTop<box.scrollTop)box.scrollTop=item.offsetTop;else if(item.offsetTop+item.offsetHeight>box.scrollTop+box.clientHeight)box.scrollTop=item.offsetTop+item.offsetHeight-box.clientHeight;},[active,expanded]);
 const select=title=>{onChange(title);setOpen(false);setActive(-1);input.current?.focus();};
 return <div className="opportunity-field"><label htmlFor={id}>{label}</label><div className="opportunity-combo"><input ref={input} id={id} role="combobox" aria-autocomplete="list" aria-expanded={expanded} aria-controls={id+"-options"} aria-activedescendant={expanded&&active>=0?id+"-"+active:undefined} aria-invalid={!!issue} aria-describedby={issue?id+"-error":undefined} value={value} maxLength={maxLength} placeholder={placeholder} autoComplete="off" disabled={disabled} onFocus={()=>setOpen(true)} onBlur={()=>{setOpen(false);setActive(-1);}} onChange={e=>{onChange(e.target.value);setOpen(true);setActive(-1);}} onKeyDown={e=>{
  if(e.key==="Escape"){e.preventDefault();setOpen(false);setActive(-1);}
  else if(e.key==="ArrowDown"&&options.length){e.preventDefault();setOpen(true);setActive(i=>(i+1)%options.length);}
  else if(e.key==="ArrowUp"&&options.length){e.preventDefault();setOpen(true);setActive(i=>i<=0?options.length-1:i-1);}
  else if(e.key==="Enter"&&expanded){e.preventDefault();if(active>=0)select(options[active]);else setOpen(false);}
 }}/><button type="button" aria-label={"Show "+label.toLowerCase()+" options"} className="opportunity-combo-trigger" disabled={disabled} onMouseDown={e=>e.preventDefault()} onClick={()=>{if(open)setOpen(false);else {input.current?.focus();setOpen(true);}}}><ChevronDown size={16}/></button>
 <ul ref={list} id={id+"-options"} role="listbox" aria-label={label+" suggestions"} className="opportunity-combo-options" hidden={!expanded}>{options.map((title,i)=><li key={title} id={id+"-"+i} role="option" aria-selected={i===active} onMouseDown={e=>e.preventDefault()} onClick={()=>select(title)}>{displayOption(title)}</li>)}</ul></div>
 {issue&&<span id={id+"-error"} className="opportunity-error" role="status">{issue}</span>}</div>
}
