import {useEffect,useRef,useState} from "react";
import {Link} from "react-router-dom";
import {getAccount} from "../../services/session.js";
import {hostedFeatureUnavailable} from "../../config/apiOrigin.js";
import {fetchProfessionalRecords,professionalRecordProjection} from "../../utils/professionalRecords.js";
const btn="resume-review-button",primary=btn+" resume-review-primary";
export default function ProfessionalRecordImport({account,onImport}){
 const [choices,setChoices]=useState(null),[selected,setSelected]=useState([]),[loading,setLoading]=useState(false),[error,setError]=useState("");
 const pending=useRef(null),alive=useRef(true);
 useEffect(()=>{alive.current=true;return()=>{alive.current=false;pending.current?.abort();};},[]);
 async function load(){
  if(hostedFeatureUnavailable("professional-records")||pending.current||getAccount()!==account)return;const ctl=new AbortController();pending.current=ctl;setLoading(true);setError("");setChoices(null);setSelected([]);
  try{const view=await fetchProfessionalRecords({signal:ctl.signal});if(!alive.current||ctl.signal.aborted||getAccount()!==account)return;setChoices(view?.entries.map(professionalRecordProjection).filter(Boolean)||[]);}
  catch{if(alive.current&&!ctl.signal.aborted&&getAccount()===account)setError("Saved professional records are unavailable. You can enter facts in the Resume editor instead.");}
  finally{if(pending.current===ctl)pending.current=null;if(alive.current&&!ctl.signal.aborted&&getAccount()===account)setLoading(false);}
 }
 if(hostedFeatureUnavailable("professional-records"))return null;
 return <div className="space-y-2"><button type="button" className={btn} disabled={loading} onClick={load}>{loading?"Loading recorded achievements…":"Choose certificates and achievements"}</button>{error&&<p role="alert" className="resume-review-muted">{error}</p>}{choices&&<div className="resume-builder-project-choices"><strong>Choose your own professional records to import</strong><p className="resume-review-muted">Only selected student-reported title, issuer and recorded issue date. No credential identifier, link, private description or inferred skill verification.</p>{choices.length?choices.map(r=><label className="resume-review-authority" key={r.id}><input type="checkbox" checked={selected.includes(r.id)} onChange={e=>setSelected(old=>e.target.checked?[...old,r.id]:old.filter(id=>id!==r.id))}/>{r.title}{r.issuer?" · "+r.issuer:""}</label>):<p className="resume-review-muted">No saved records available. <Link to="/profile#professional-records">Manage certificates and achievements</Link></p>}<div className="resume-review-actions"><button className={primary} type="button" disabled={!selected.length} onClick={()=>{if(getAccount()!==account)return;onImport(choices,selected);setChoices(null);setSelected([]);}}>Add selected records</button><button className={btn} type="button" onClick={()=>{setChoices(null);setSelected([]);}}>Cancel</button></div></div>}</div>;
}
