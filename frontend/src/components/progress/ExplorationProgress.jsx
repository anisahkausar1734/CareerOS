import {useEffect,useRef,useState} from "react";
import {Link} from "react-router-dom";
import axios from "axios";
import {Compass,ArrowRight,RefreshCw} from "lucide-react";
import {API_ORIGIN,hostedFeatureUnavailable} from "../../config/apiOrigin.js";
import {getAccount} from "../../services/session.js";
import {validExplorerView} from "../../utils/careerExplorerUi.js";
export default function ExplorationProgress({account}){
 const [view,setView]=useState(null),[loading,setLoading]=useState(false),[error,setError]=useState("");
 const pending=useRef(null);
 useEffect(()=>()=>pending.current?.abort(),[]);
 async function load(){
  if(hostedFeatureUnavailable("explorer-saved")||pending.current||getAccount()!==account)return;const ctl=new AbortController();pending.current=ctl;setLoading(true);setError("");
  try{const {data}=await axios.get(API_ORIGIN+"/api/career-explorer/saved",{signal:ctl.signal,timeout:8000});if(ctl.signal.aborted||getAccount()!==account)return;if(!validExplorerView(data))throw Error("Invalid exploration");setView({paths:data.entries.length,shortlisted:data.entries.filter(x=>x.status==="SHORTLISTED").length,tried:data.entries.filter(x=>x.activityTried===true).length});}
  catch{if(!ctl.signal.aborted&&getAccount()===account){setView(null);setError("Saved exploration could not be loaded.");}}
  finally{if(pending.current===ctl)pending.current=null;if(!ctl.signal.aborted&&getAccount()===account)setLoading(false);}
 }
 return <section className="progress-card career-panel" aria-label="Career exploration record"><div className="progress-section-heading"><h2><Compass size={20}/> Career exploration</h2><Link className="progress-link" to="/career-explorer">Manage exploration <ArrowRight size={14}/></Link></div><p className="progress-muted">A current record of paths you chose to explore, not a skill score or dated activity history. Your reflections stay in Career Explorer and are excluded from snapshots and reports.</p>{hostedFeatureUnavailable("explorer-saved")?<p className="progress-muted">Closed pilot: saved exploration is unavailable; browse with fictional page-session choices.</p>:<><button type="button" className="progress-button justify-self-start" disabled={loading} onClick={load}><RefreshCw size={15}/> {loading?"Loading…":view?"Refresh exploration":"Show saved exploration counts"}</button>{error&&<p role="alert" className="progress-notice">{error}</p>}{view&&<dl className="progress-dim-grid">{[["Saved career paths",view.paths],["Shortlisted",view.shortlisted],["Activities marked tried",view.tried]].map(([label,n])=><div key={label}><dt className="progress-muted">{label}</dt><dd className="font-semibold">{n}</dd></div>)}</dl>}</>}</section>;
}
