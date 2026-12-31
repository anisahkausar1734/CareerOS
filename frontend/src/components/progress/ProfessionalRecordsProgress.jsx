import {useEffect,useRef,useState} from "react";
import {Link} from "react-router-dom";
import {Award,RefreshCw,ArrowRight} from "lucide-react";
import {hostedFeatureUnavailable} from "../../config/apiOrigin.js";
import {getAccount} from "../../services/session.js";
import {fetchProfessionalRecords} from "../../utils/professionalRecords.js";
export default function ProfessionalRecordsProgress({account}){
 const [counts,setCounts]=useState(null),[busy,setBusy]=useState(false),[error,setError]=useState("");
 const pending=useRef(null),alive=useRef(true);
 useEffect(()=>{alive.current=true;return()=>{alive.current=false;pending.current?.abort();};},[]);
 async function load(){
  if(hostedFeatureUnavailable("professional-records")||pending.current||getAccount()!==account)return;const ctl=new AbortController();pending.current=ctl;setBusy(true);setError("");
  try{const view=await fetchProfessionalRecords({signal:ctl.signal});if(!alive.current||ctl.signal.aborted||getAccount()!==account)return;const entries=view.entries;setCounts({total:entries.length,learning:entries.filter(e=>["CERTIFICATE","COURSE","WORKSHOP"].includes(e.type)).length,achievements:entries.filter(e=>["AWARD","ACHIEVEMENT","COMPETITION"].includes(e.type)).length,other:entries.filter(e=>["PUBLICATION","OTHER"].includes(e.type)).length});}
  catch{if(alive.current&&!ctl.signal.aborted&&getAccount()===account){setCounts(null);setError("Professional record counts are unavailable. Try again when ready.");}}
  finally{if(pending.current===ctl)pending.current=null;if(alive.current&&!ctl.signal.aborted&&getAccount()===account)setBusy(false);}
 }
 return <details className="progress-collapse"><summary><Award size={18}/> Certificates and achievements</summary><p className="progress-muted">Current student-reported records only, not independently verified credentials, skill proof or dated progress snapshots. Private identifiers, links and notes are not displayed here.</p>{hostedFeatureUnavailable("professional-records")?<p className="progress-muted">Private saved records are unavailable in the closed hosted pilot.</p>:<><button type="button" className="progress-button" disabled={busy} onClick={load}><RefreshCw size={15}/> {busy?"Loading…":counts?"Refresh professional records":"Show professional record counts"}</button>{error&&<p role="alert" className="progress-notice">{error}</p>}{counts&&<dl className="progress-dim-grid">{[["Saved records",counts.total],["Certificates, courses, workshops",counts.learning],["Achievements, awards, competitions",counts.achievements],["Publications and other",counts.other]].map(([label,value])=><div key={label}><dt className="progress-muted">{label}</dt><dd className="font-semibold">{value}</dd></div>)}</dl>}</>}<div className="progress-actions"><Link className="progress-link" to="/profile#professional-records">Manage records <ArrowRight size={14}/></Link><Link className="progress-link" to="/project-intelligence?view=professional-portfolio">Select portfolio facts <ArrowRight size={14}/></Link></div></details>;
}
