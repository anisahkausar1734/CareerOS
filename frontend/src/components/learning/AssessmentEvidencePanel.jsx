import {useEffect,useRef,useState,useSyncExternalStore} from "react";
import {Link} from "react-router-dom";
import axios from "axios";
import {ClipboardCheck,ArrowRight,RefreshCw} from "lucide-react";
import {getAccount,subscribeAccount} from "../../services/session.js";
import {getOpportunitySessionRevision} from "../../utils/opportunityHandoff.js";
import {API_ORIGIN,hostedFeatureUnavailable} from "../../config/apiOrigin.js";
import {completedPracticeEvidence} from "../../utils/assessmentEvidence.js";
function Evidence({account,role}){
 const [rows,setRows]=useState(null),[loading,setLoading]=useState(false),[error,setError]=useState("");
 const pending=useRef(null);
 useEffect(()=>()=>pending.current?.abort(),[]);
 async function load(){
  if(hostedFeatureUnavailable("interview-sessions")||pending.current||getAccount()!==account)return;
  const ctl=new AbortController();pending.current=ctl;setLoading(true);setError("");
  try{const {data}=await axios.get(API_ORIGIN+"/api/interview-practice/sessions",{signal:ctl.signal,timeout:8000});if(ctl.signal.aborted||getAccount()!==account)return;const value=completedPracticeEvidence(data,role);if(!value)throw Error("Invalid history");setRows(value);}
  catch{if(!ctl.signal.aborted&&getAccount()===account){setRows(null);setError("Your saved practice evidence is unavailable. Retry when ready.");}}
  finally{if(pending.current===ctl)pending.current=null;if(!ctl.signal.aborted&&getAccount()===account)setLoading(false);}
 }
 return <section className="career-panel skill-development-card space-y-3" aria-label="Recorded assessment evidence"><div className="flex flex-wrap justify-between gap-3"><div><h2 className="text-lg font-bold flex gap-2 items-center"><ClipboardCheck size={20}/> Put your learning into practice</h2><p className="skill-development-muted text-sm">Use authored objective questions and written self-review to check understanding. Your declared Skill Gap rubric stays separate; no skill is added or graded automatically.</p></div><Link className="skill-development-secondary" to="/interview-prep">Interview &amp; Placement Prep <ArrowRight size={15}/></Link></div>
 {hostedFeatureUnavailable("interview-sessions")?<p className="skill-development-muted text-sm">Closed pilot: fictional practice can be tried in the browser; private saved assessment records are not available.</p>:<><p className="skill-development-muted text-sm">{role?"Current role and general practice sessions; other recorded roles are not merged into this comparison.":"No current target recorded. Review actual completed practice by its recorded scope."} Open a session for its exact topic evidence and answer explanations.</p><button type="button" className="skill-development-secondary" disabled={loading} onClick={load}><RefreshCw size={15}/> {loading?"Loading practice…":rows?"Refresh recorded practice":"Show recorded practice evidence"}</button>{error&&<p role="alert" className="skill-development-note">{error}</p>}
 {rows&&(!rows.length?<p className="skill-development-note">No relevant completed saved practice is recorded. This is not a skill gap.</p>:<div className="grid sm:grid-cols-2 gap-3">{rows.slice(0,4).map(r=><article className="skill-development-subcard space-y-2" key={r.id}><h3 className="font-semibold">{r.role||"General practice"} · {r.level||"Level not recorded"}</h3><p className="skill-development-muted text-xs">{r.mode} · {r.scope==="CURRENT_ROLE"?"Current recorded role":r.scope==="GENERAL"?"General practice":"Other recorded scope"}</p><p className="text-sm">{r.objectiveCorrect!==null&&r.objectiveAnswered>0?r.objectiveCorrect+" / "+r.objectiveAnswered+" answered objective questions correct":"No comparable objective answers recorded"}</p><p className="skill-development-muted text-xs">{r.writtenSelfReviewed??"Unknown"} written responses self-reviewed; not an objective grade.</p><Link className="skill-development-textlink" to={r.path}>Review exact completed session <ArrowRight size={14}/></Link></article>)}</div>)}</>}
 </section>;
}
export default function AssessmentEvidencePanel({role=""}){const account=useSyncExternalStore(subscribeAccount,getAccount,getAccount),revision=useSyncExternalStore(subscribeAccount,getOpportunitySessionRevision,getOpportunitySessionRevision);return account?<Evidence key={revision+":"+role} account={account} role={role}/>:null;}
