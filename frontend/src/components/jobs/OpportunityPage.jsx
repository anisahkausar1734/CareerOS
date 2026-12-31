import {PageHeader} from "../PageLayout.jsx";
import AiFeatureLink from "../copilot/AiFeatureLink.jsx";
import {useCallback,useEffect,useMemo,useRef,useState,useSyncExternalStore} from "react";
import axios from "axios";
import {Link,useSearchParams,useLocation} from "react-router-dom";
import {opportunityMode} from "../../utils/opportunityRoutes.js";
import {BriefcaseBusiness,GraduationCap,BookOpen,Code2,FolderCode,Target,Search,ClipboardList,SlidersHorizontal,RefreshCw,ChevronDown,ShieldCheck} from "lucide-react";
import {API_ORIGIN,hostedFeatureUnavailable,isFullInvite} from "../../config/apiOrigin.js";
import {getAccount,subscribeAccount} from "../../services/session.js";
import {peekTrackedOpportunity,takeTrackedOpportunity} from "../../utils/trackedOpportunityHandoff.js";
import {getOpportunitySessionRevision} from "../../utils/opportunityHandoff.js";
import JobSkeleton from "./JobSkeleton";
import {opportunityError,opportunityTime} from "./opportunityUtils.js";
import OpportunityManualForm from "./OpportunityManualForm.jsx";
import OpportunityMatch from "./OpportunityMatch.jsx";
import {assessJob} from "./opportunityAssessmentAdapter.js";
import {portfolioEndpoint,portfolioRecords,portfolioRecordPath} from "../../utils/resumePortfolio.js";
import {primaryMetadataRow,matchesReviewData,sameReviewRecord,reviewRevision} from "../../utils/resumeSessionReview.js";
import {CatalogPicker,Information,ModeTabs} from "./OpportunityInputControls.jsx";
import {suggestedOpportunityRoles,suggestOpportunityRoles,suggestOpportunityCities,resolveOpportunityRole,resolveOpportunityCity,validateOpportunitySearch,defaultOpportunityFilters,rememberOpportunitySearch,INTERNSHIP_CATEGORIES,matchesInternshipCategory} from "../../utils/opportunitySearchInputs.js";
import "../../styles/resumeCenterReview.css";

const emptyFilters={role:"",city:"",workMode:"",employmentType:"",experience:"",dreamCompany:""};
const emptyLocal={company:"",sort:"match",eligibility:"",minimum:"",posting:"",internshipCategory:""};
const button="resume-review-button";
const keys=new WeakMap();let nextKey=0;
function accountKey(account){if(!keys.has(account))keys.set(account,++nextKey);return keys.get(account);}
const stage=value=>typeof value==="string"&&value.trim()?value.trim():"Not recorded";
const studentError=e=>e?.response?.status===401||e?.response?.status===403?opportunityError(e):e?.response?.status===429?"Live search is temporarily unavailable. Analyze an opportunity from another source or try again later.":"Live search could not retrieve results. Try again later or analyze an opportunity from another source.";
function ProfileItem({icon:Icon,label,value}){return <div className="opportunity-profile-item"><Icon size={18} aria-hidden="true"/><div><span>{label}</span><strong>{value}</strong></div></div>}
function ResumeMatching({account,onEvidence,refreshVersion}){
 const [rows,setRows]=useState(null),[selected,setSelected]=useState(""),[notice,setNotice]=useState(""),[loading,setLoading]=useState(false);
 const selectedRow=useRef(null),controller=useRef(null),generation=useRef(0),onEvidenceRef=useRef(onEvidence);
 useEffect(()=>{onEvidenceRef.current=onEvidence;},[onEvidence]);
 useEffect(()=>()=>{controller.current?.abort();generation.current++;},[]);
 const load=useCallback(async(mode)=>{
  if(hostedFeatureUnavailable("resume-private")||getAccount()!==account)return;
  controller.current?.abort();const ctl=new AbortController();controller.current=ctl;const token=++generation.current;
  const valid=()=>!ctl.signal.aborted&&generation.current===token&&getAccount()===account;
  setLoading(true);setNotice("Loading private Resume choices…");
  try{
   const requests=await Promise.allSettled([axios.get(API_ORIGIN+"/api/resumes/"+encodeURIComponent(account.email),{signal:ctl.signal,timeout:8000}),axios.get(API_ORIGIN+portfolioEndpoint,{signal:ctl.signal,timeout:8000})]);
   if(!valid())return;const primary=requests[0].status==="fulfilled"?primaryMetadataRow(requests[0].value.data,account):null,additional=requests[1].status==="fulfilled"?portfolioRecords(requests[1].value.data):null;
   const choices=[...(primary&&reviewRevision(primary.uploadedAt)?[{...primary,label:"Current personal Resume"}]:[]),...(additional||[]).filter(row=>reviewRevision(row.uploadedAt))];
   setRows(choices);
   if(mode==="sync"&&selectedRow.current){
    const row=choices.find(r=>sameReviewRecord(r,selectedRow.current));
    if(!row){selectedRow.current=null;setSelected("");onEvidenceRef.current(null);setNotice("The selected Resume changed or is unavailable. Choose its current version again.");return;}
    const result=await axios.get(API_ORIGIN+(row.primary?"/api/resume-analysis/me":portfolioRecordPath(row.recordId)+"/review"),{signal:ctl.signal,timeout:8000});
    if(!valid())return;
    if(!matchesReviewData(row,result.data)||result.data?.status!=="READY"||!result.data.catalogEvidence){selectedRow.current=null;setSelected("");onEvidenceRef.current(null);setNotice("Resume evidence is unavailable. Choose a reviewed Resume.");return;}
    onEvidenceRef.current(result.data);setNotice("Selected Resume evidence is included locally.");return;
   }
   setNotice(choices.length?"Select a saved personal PDF. Only detected skill labels are used.":"No reviewed or saved Resume PDF available. Continue without one or open Resume Center.");
  }catch{if(valid()){setRows([]);selectedRow.current=null;setSelected("");onEvidenceRef.current(null);setNotice("Could not retrieve your saved Resume choices.");}}
  finally{if(valid())setLoading(false);}
 },[account]);
 // Existing matching evidence is refreshed only after a previously deliberate selection.
 const lastRefresh=useRef(refreshVersion);
 useEffect(()=>{if(lastRefresh.current===refreshVersion)return;lastRefresh.current=refreshVersion;if(selectedRow.current)load("sync");},[refreshVersion,load]);
 async function choose(value){
  if(value==="load"){await load("choose");return;}
  controller.current?.abort();const ctl=new AbortController();controller.current=ctl;const token=++generation.current;
  const valid=()=>!ctl.signal.aborted&&generation.current===token&&getAccount()===account;
  setSelected(value);selectedRow.current=null;onEvidenceRef.current(null);setNotice("");if(!value||hostedFeatureUnavailable("resume-private")){setLoading(false);return;}
  const row=rows?.find(r=>r.recordId===value);if(!row){setNotice("Choose a current saved Resume.");return;}
  setLoading(true);setNotice("Reading private Resume evidence…");
  try{const {data}=await axios.get(API_ORIGIN+(row.primary?"/api/resume-analysis/me":portfolioRecordPath(row.recordId)+"/review"),{signal:ctl.signal,timeout:8000});if(!valid())return;if(!matchesReviewData(row,data)||data.status!=="READY"||!data.catalogEvidence){setNotice("No usable skill evidence for this Resume version. Review it in Resume Center first.");return;}selectedRow.current=row;onEvidenceRef.current(data);setNotice("Selected Resume evidence is included locally.");}
  catch{if(valid())setNotice("Could not load this Resume evidence.");}finally{if(valid())setLoading(false);}
 }
 const selectedMetadata=rows?.find(r=>r.recordId===selected);
 return <div className="opportunity-resume-row"><div className="opportunity-resume-control"><label htmlFor="opportunity-resume">Resume for Matching <span className="opportunity-muted">(optional)</span></label>{hostedFeatureUnavailable("resume-private")?<span className="opportunity-muted">Private Resume matching is unavailable here. Continue without a Resume.</span>:<select id="opportunity-resume" aria-label="Resume for Matching" value={selected} disabled={loading} onChange={e=>choose(e.target.value)}><option value="">Continue without a Resume</option>{rows===null&&<option value="load">Choose a saved personal Resume</option>}{rows?.map(row=><option key={row.recordId} value={row.recordId}>{row.fileName||row.label||"Saved Resume"}{row.uploadedAt?" · "+new Date(row.uploadedAt).toLocaleDateString():""}</option>)}{rows!==null&&<option value="load">Refresh saved Resume choices</option>}</select>}</div>
 <div className="opportunity-links"><Link to="/resume-center">Resume Center</Link><Link to="/resume-center?view=builder">Create Resume</Link>{!hostedFeatureUnavailable("resume-private")&&<Link to="/resume-center?view=details">Upload Resume</Link>}</div>{selectedMetadata?.uploadedAt&&<span className="opportunity-muted">Selected version: {new Date(selectedMetadata.uploadedAt).toLocaleString()}</span>}{notice&&<p role="status" className="opportunity-muted basis-full">{notice}</p>}</div>;
}
export default function OpportunityPage({internship=false}){
 const account=useSyncExternalStore(subscribeAccount,getAccount,getAccount),revision=useSyncExternalStore(subscribeAccount,getOpportunitySessionRevision,getOpportunitySessionRevision);
 return account?<Workspace key={accountKey(account)+":"+revision+":"+internship} account={account} internship={internship}/>:null;
}
function Workspace({account,internship}){
 const noun=internship?"internships":"jobs",Title=internship?"Internship Opportunities":"Job Opportunities";
 const [context,setContext]=useState(null),[contextError,setContextError]=useState(""),[filterDraft,setFilterDraft]=useState(null),[result,setResult]=useState(null),[error,setError]=useState(""),[loading,setLoading]=useState(false),[validated,setValidated]=useState(false);
 const [searchParams,setSearchParams]=useSearchParams(),mode=isFullInvite()&&searchParams.get("mode")!=="explore"?"manual":opportunityMode(searchParams),location=useLocation();
 const handoffId=location.state?.trackedOpportunityHandoffId,destination=internship?"/internships":"/jobs";
 const [trackedContext]=useState(()=>mode==="manual"&&location.pathname===destination?peekTrackedOpportunity(account,destination,handoffId):null);
 useEffect(()=>{if(trackedContext)takeTrackedOpportunity(account,destination,handoffId);},[account,destination,handoffId,trackedContext]);
 const [manual,setManual]=useState(null),[local,setLocal]=useState(emptyLocal),[evidence,setEvidence]=useState({}),[refresh,setRefresh]=useState(0),[resumeReview,setResumeReview]=useState(null),[matchExplore,setMatchExplore]=useState(true),[recent,setRecent]=useState([]);
 const [providerConsent,setProviderConsent]=useState(""),[providerBlocked,setProviderBlocked]=useState(false);
 const pending=useRef(false),searchController=useRef(null),lastRefresh=useRef(0);
 const profile=evidence.profile,projects=Array.isArray(evidence.projects)?evidence.projects:null;
 const suggested=useMemo(()=>suggestedOpportunityRoles(context,profile,projects,{limit:6,internship}),[context,profile,projects,internship]);
 const defaults=defaultOpportunityFilters();
 const filters=filterDraft||defaults;
 const validation=validateOpportunitySearch(filters,context,internship),issues=validation.errors||{};
 const consentRequired=isFullInvite(),exactSearch=validation.ok?JSON.stringify(validation.payload):"",consented=!consentRequired||!!exactSearch&&providerConsent===exactSearch;
 const roleUnsupported=!!filters.role&&!resolveOpportunityRole(filters.role,context),cityUnsupported=!!filters.city&&!resolveOpportunityCity(filters.city,context);
 const change=(key,value)=>{if(pending.current)return;setProviderConsent("");setError("");setFilterDraft(prev=>({...prev||defaults,[key]:value}));};
 const refreshEvidence=useCallback(()=>{lastRefresh.current=Date.now();setRefresh(v=>v+1);},[]);
 useEffect(()=>{const ctl=new AbortController();axios.get(API_ORIGIN+"/api/opportunities/context",{signal:ctl.signal,timeout:8000}).then(({data})=>{if(getAccount()!==account||ctl.signal.aborted)return;setContext(data);}).catch(e=>{if(!ctl.signal.aborted&&getAccount()===account)setContextError(studentError(e));});return()=>ctl.abort();},[account]);
 useEffect(()=>{const ctl=new AbortController();const paths={profile:"/api/student-profile/"+encodeURIComponent(account.email),projects:"/api/portfolio/me"};
  for(const [k,path] of Object.entries(paths))axios.get(API_ORIGIN+path,{signal:ctl.signal,timeout:8000}).then(({data})=>{if(!ctl.signal.aborted&&getAccount()===account)setEvidence(old=>({...old,[k]:k==="profile"&&data?.email!==account.email?null:data}));}).catch(()=>{if(!ctl.signal.aborted&&getAccount()===account)setEvidence(old=>({...old,[k]:null}));});
  return()=>ctl.abort();
 },[account,refresh]);
 useEffect(()=>{const focus=()=>{if(document.visibilityState==="visible"&&Date.now()-lastRefresh.current>15000)refreshEvidence();};window.addEventListener("focus",focus);document.addEventListener("visibilitychange",focus);return()=>{window.removeEventListener("focus",focus);document.removeEventListener("visibilitychange",focus);};},[refreshEvidence]);
 useEffect(()=>()=>searchController.current?.abort(),[]);
 const ownCandidate=useMemo(()=>({profile:profile||null,projects,resumeReview}),[profile,projects,resumeReview]);
 const candidate=useMemo(()=>!matchExplore?{profile:null,projects:null,resumeReview:null}:ownCandidate,[matchExplore,ownCandidate]);
 const setModeSafe=id=>{setProviderConsent("");const next=new URLSearchParams(searchParams);if(id==="manual")next.set("mode","analyze");else if(isFullInvite())next.set("mode","explore");else next.delete("mode");setSearchParams(next,{replace:true});setError("");};
 function reset(){if(pending.current)return;setProviderConsent("");setFilterDraft(null);setLocal(emptyLocal);setValidated(false);setError("");}
 async function search(event){event.preventDefault();if(hostedFeatureUnavailable("provider-jsearch")||providerBlocked||!context?.configured||pending.current||!consented)return;setValidated(true);
  if(!validation.ok){setError("Choose a supported catalog role and location for live search. Custom opportunities can be analyzed without live search.");return;}
  pending.current=true;setLoading(true);setError("");const ctl=new AbortController();searchController.current=ctl;
  const payload=validation.payload;setProviderConsent("");
  setRecent(prev=>rememberOpportunitySearch(prev,filters,context,internship));
  try{const {data}=await axios.post(API_ORIGIN+"/api/"+noun+"/search",payload,{signal:ctl.signal,timeout:30000,...(isFullInvite()?{headers:{"X-CareerOS-Provider-Consent":"jsearch"}}:{})});if(!Array.isArray(data?.jobs))throw Error("Invalid search response");if(getAccount()===account&&!ctl.signal.aborted)setResult({...data,searchRole:payload.role,searchLocation:payload.city,searchWorkMode:payload.workMode});}
  catch(e){if(getAccount()===account&&!ctl.signal.aborted){if(isFullInvite()&&[403,429,503].includes(e.response?.status))setProviderBlocked(true);setError(studentError(e));}}
  finally{if(!ctl.signal.aborted){setLoading(false);pending.current=false;}}
 }
 const ranked=useMemo(()=>{const jobs=Array.isArray(result?.jobs)?result.jobs:[],seen=new Set();return jobs.filter(j=>j?.id&&!seen.has(j.id)&&seen.add(j.id)).map((job,index)=>({job,index,a:assessJob(job,candidate,internship)})).filter(({job,a})=>(!local.company||String(job.company).toLowerCase().includes(local.company.toLowerCase()))&&(!local.eligibility||a.eligibility?.status===local.eligibility)&&(!local.minimum||typeof a.score==="number"&&a.score>=Number(local.minimum))&&(!internship||matchesInternshipCategory(job,local.internshipCategory))&&(!local.posting||Number.isFinite(Date.parse(job.postedAt))&&Number.isFinite(Date.parse(result.fetchedAt))&&Date.parse(job.postedAt)>=Date.parse(result.fetchedAt)-Number(local.posting)*86400000)).sort((a,b)=>local.sort==="original"?a.index-b.index:local.sort==="recent"?(Date.parse(b.job.postedAt)||0)-(Date.parse(a.job.postedAt)||0)||a.index-b.index:Number(a.a.eligibility?.status==="NOT_SATISFIED")-Number(b.a.eligibility?.status==="NOT_SATISFIED")||(b.a.score??-1)-(a.a.score??-1)||a.index-b.index)},[result,candidate,local,internship]);
 const unavailable=hostedFeatureUnavailable("provider-jsearch")||providerBlocked||!context?.configured,altered=Object.keys(emptyFilters).some(k=>filters[k]!==defaults[k])||Object.keys(emptyLocal).some(k=>local[k]!==emptyLocal[k]);
 const roleSuggestions=(query)=>suggestOpportunityRoles(query,context);
 const citySuggestions=(query)=>suggestOpportunityCities(query,context);
 const visibleSearch=mode!=="manual";
 return <div className="career-workspace min-w-0"><div className="opportunity-workspace career-feature-content">
 <PageHeader icon={BriefcaseBusiness} title={Title} description={internship?"Find internships and check requirements against your recorded profile.":"Find jobs and check requirements against your recorded skills and goals."} actions={<><Link className="career-page-action" to="/application-tracker"><ClipboardList size={16}/> My Applications</Link><AiFeatureLink feature={mode==="manual"?"OPPORTUNITY_ANALYZE":internship?"INTERNSHIPS":"JOBS"} className="career-page-action" disabled={loading} onClick={e=>{if(mode==="manual"&&!window.confirm("Leave this opportunity workspace? Unsaved analysis inputs may be lost. No listing text, Resume or provider results are transferred."))e.preventDefault();}}>AI guidance</AiFeatureLink></>}/>
 <ModeTabs mode={mode} onChange={setModeSafe}/>
 <section className="career-panel opportunity-panel opportunity-profile-card" aria-label="Your Career Profile" hidden={mode==="manual"}><details id="opportunity-profile-details" className="career-clarity-stack"><summary className="career-clarity-summary">Your Career Profile{hostedFeatureUnavailable("resume-private")?" · Resume matching unavailable":" & Resume matching (optional)"}{resumeReview?" · Resume included":""}</summary><div className="opportunity-profile-top"><div className="opportunity-heading-line"><h2>Your Career Profile</h2><Information label="About Career Profile">CareerOS uses your recorded skills, projects, experience and selected resume to personalize recommendations. Recorded information may be self-reported, and missing information does not necessarily indicate a lack of ability.</Information></div><div className="opportunity-links"><Link to="/profile/edit">View Profile</Link><Link to="/skill-gap">View Skills</Link><Link to="/projects">Project Intelligence</Link><button className="opportunity-icon-button" type="button" aria-label="Sync profile" title="Sync your latest profile and project evidence" onClick={refreshEvidence}><RefreshCw size={16}/></button></div></div>
 <div className="opportunity-profile-grid"><ProfileItem icon={Target} label="Career role" value={profile?.exploring?"Need guidance":profile?.dreamRole||"Not selected"}/><ProfileItem icon={GraduationCap} label="Academic stage" value={stage(profile?.currentYear)}/><ProfileItem icon={BookOpen} label="Branch / field" value={stage(profile?.branch)}/><ProfileItem icon={Code2} label="Recorded skills" value={Array.isArray(profile?.skills)?String(profile.skills.length):"Not available"}/><ProfileItem icon={FolderCode} label="Recorded projects" value={projects?String(projects.length):"Not available"}/></div>
 <ResumeMatching account={account} onEvidence={setResumeReview} refreshVersion={refresh}/>
 </details></section>
 <section className="opportunity-mode-panel" hidden={!visibleSearch} role="tabpanel" id="opp-panel-search" aria-labelledby="opp-tab-explore">
 <form noValidate onSubmit={search} className="career-panel opportunity-panel">
 <div className="opportunity-search-head"><div className="opportunity-heading-line"><h2>{internship?"Find Your Next Internship":"Find Your Next Opportunity"}</h2><Information label="Search Information" text>Results come from external listings. Coverage may be limited. Some filters depend on available listing information. Check original application links and verify requirements.</Information></div>{altered&&<button type="button" className={button} onClick={reset} disabled={loading}>Reset Filters</button>}</div>
 <label className="text-sm flex items-center gap-2"><input type="checkbox" checked={matchExplore} onChange={e=>setMatchExplore(e.target.checked)}/> Use my Career Profile for local matching</label>
 {suggested.length>0&&<div className="space-y-2"><h3>Suggested Roles</h3><div className="opportunity-chips">{suggested.map(({role,reason})=><button type="button" key={role} className="opportunity-chip" title={reason} aria-pressed={filters.role===role} onClick={()=>change("role",role)} disabled={loading}>{role}</button>)}</div></div>}
 <fieldset disabled={loading} className="min-w-0 space-y-3"><div className="opportunity-grid">
 <CatalogPicker label={internship?"Target Role or Domain":"Target Role"} value={filters.role} onChange={v=>change("role",v)} choices={context?.roles||[]} suggestions={roleSuggestions} placeholder="Select or type a role" issue={roleUnsupported?"Not in the supported search catalog. Select a listed role or use Analyze an Opportunity.":validated?issues.role:""} disabled={loading}/>
 <CatalogPicker label="Location" value={filters.city==="India"?"Anywhere in India":filters.city} onChange={v=>change("city",v)} choices={context?.cities||[]} suggestions={citySuggestions} placeholder="Select or type a location" displayOption={label=>label==="India"?"Anywhere in India":label} issue={cityUnsupported?"Choose a supported Indian location. Custom locations can be analyzed locally.":validated?issues.city:""} disabled={loading}/>
 <label className="opportunity-field">Work Mode<select value={filters.workMode} onChange={e=>change("workMode",e.target.value)}><option value="">Any work mode</option><option>Remote</option><option>Hybrid</option><option>Onsite</option></select></label>
 {internship?<div className="opportunity-field"><div className="opportunity-heading-line"><label htmlFor="opp-internship-type">Internship Type</label><Information label="About internship types">Local title-based classification of retrieved internships, not a separate provider search. Unknown titles remain unclassified.</Information></div><select id="opp-internship-type" value={local.internshipCategory} onChange={e=>setLocal(v=>({...v,internshipCategory:e.target.value}))}>{INTERNSHIP_CATEGORIES.map(item=><option key={item.id} value={item.id}>{item.label}</option>)}</select></div>:<label className="opportunity-field">Employment Type<select value={filters.employmentType} onChange={e=>change("employmentType",e.target.value)}><option value="">Any employment type</option><option value="FULLTIME">Full-time</option><option value="PARTTIME">Part-time</option><option value="CONTRACTOR">Contract</option></select></label>}
 </div><details className="opportunity-advanced"><summary><SlidersHorizontal size={16}/> More Filters <ChevronDown size={15}/></summary><div className="opportunity-grid mt-3"><div className="opportunity-field"><div className="opportunity-heading-line"><label htmlFor="opp-experience">Experience Level</label><Information label="About experience levels">Provider experience categories are approximate and may omit suitable listings. Requirements vary by vacancy.</Information></div><select id="opp-experience" value={filters.experience} onChange={e=>change("experience",e.target.value)}><option value="">Any experience</option><option value="Fresher">Fresher / no experience</option><option value="1-3 Years">Entry-level / junior (under 3 years)</option><option value="3-5 Years">Experienced (more than 3 years)</option></select></div><div className="opportunity-field"><div className="opportunity-heading-line"><label htmlFor="opp-company">Company</label><Information label="About company filtering">Filters only the currently retrieved listings, not every vacancy from that company. No search request is made.</Information></div><input id="opp-company" aria-label="Company (local)" maxLength={80} placeholder="Search for a company" value={local.company} onChange={e=>setLocal(v=>({...v,company:e.target.value}))}/></div>{result&&<><label className="opportunity-field">Posting date (local)<select value={local.posting} onChange={e=>setLocal(v=>({...v,posting:e.target.value}))}><option value="">Any / unknown</option><option value="7">Last 7 days at retrieval</option><option value="14">Last 14 days at retrieval</option><option value="30">Last 30 days at retrieval</option></select></label><label className="opportunity-field">Eligibility (local)<select value={local.eligibility} onChange={e=>setLocal(v=>({...v,eligibility:e.target.value}))}><option value="">All statuses</option><option value="SATISFIED">Documented satisfied</option><option value="UNKNOWN">Needs confirmation</option><option value="NOT_SATISFIED">Mandatory condition not satisfied</option></select></label><label className="opportunity-field">Evidence match score (local)<select value={local.minimum} onChange={e=>setLocal(v=>({...v,minimum:e.target.value}))}><option value="">Any / not assessed</option><option value="50">50% or above</option><option value="75">75% or above</option></select></label></>}</div></details></fieldset>
 {consentRequired&&!unavailable&&validation.ok&&<section className="career-panel opportunity-panel" aria-label="Exact public search preview"><h3>Review the public search</h3><p>Provider query: {validation.payload.role} · {validation.payload.city} · {validation.payload.workMode||"Any work mode"} · {validation.payload.employmentType||"Any employment type"} · {validation.payload.experience||"Any experience"}</p><p className="opportunity-muted">Only these generic search filters go to JSearch. Your saved profile, skills, project records and resume remain in CareerOS for local ranking.</p><label className="flex gap-2 items-start"><input type="checkbox" checked={consented} disabled={loading} onChange={e=>setProviderConsent(e.target.checked?exactSearch:"")}/>I authorize this exact JSearch request once.</label></section>}
 <div className="opportunity-search-footer"><div className="opportunity-privacy"><ShieldCheck size={17}/> Private profile matching <Information label="About private profile matching">Only necessary search parameters are sent to the external opportunity provider. Your personal profile, academic records, private projects, resume and recorded skills remain within CareerOS for local matching.</Information></div><button type="submit" className={button+" resume-review-primary"} disabled={loading||unavailable||roleUnsupported||cityUnsupported||!filters.role||!filters.city||!consented}><Search size={17}/>{loading?"Finding…":internship?"Find Internships":"Find Jobs"}</button></div>
 {unavailable&&<div className="opportunity-notice" role="status"><div><strong>Live search is currently unavailable.</strong> You can still analyze opportunities from other sources. {providerBlocked&&"Reload to re-check the configured provider window; no automatic retry."}</div><button type="button" onClick={()=>setModeSafe("manual")}>Analyze an Opportunity →</button></div>}
 {contextError&&<p className="opportunity-muted" role="status">{contextError}</p>}
 </form>
 {recent.length>0&&<section className="career-panel opportunity-panel mt-4"><h3>Recent Searches</h3><div className="opportunity-chips">{recent.map((entry,i)=><button key={i} className="opportunity-chip" onClick={()=>{setProviderConsent("");setFilterDraft({...entry});setError("");}}>{entry.role} · {entry.city}</button>)}</div><p className="opportunity-muted">Restore these filters without searching. History stays in this session.</p></section>}
 {loading&&<JobSkeleton/>}{error&&<section role="alert" className="opportunity-notice mt-4"><strong>Search unavailable</strong><p>{error}</p>{result&&<p>Previously retrieved results remain below; check their original sources.</p>}</section>}
 {result&&<section className="space-y-4 mt-4"><div className="career-panel opportunity-panel"><div className="flex flex-wrap gap-3 justify-between items-start"><div><h2>{ranked.length} of {result.jobs.length} retrieved {noun}</h2><p className="opportunity-muted">{result.source} · {result.cacheHit?"Cached":"Retrieved"} {opportunityTime(result.fetchedAt)} · {result.searchRole} · {result.searchLocation}{result.searchWorkMode?" · "+result.searchWorkMode:""}. Confirm availability at original source.</p></div><label className="opportunity-field">Sort (local)<select value={local.sort} onChange={e=>setLocal(v=>({...v,sort:e.target.value}))}><option value="match">Best match</option><option value="recent">Recently posted</option><option value="original">Returned order</option></select></label></div></div>
 {ranked.length?<div className="grid lg:grid-cols-2 gap-4">{ranked.map(({job})=><OpportunityMatch key={job.id} job={job} candidate={candidate} internship={internship} account={account}/>)}</div>:<p className="career-panel p-4">No listings in this view. Clear local filters or explicitly submit a wider search.</p>}</section>}</section>
 <section className="opportunity-mode-panel space-y-4" role="tabpanel" id="opp-panel-manual" aria-labelledby="opp-tab-manual" hidden={mode!=="manual"}><OpportunityManualForm account={account} internship={internship} trackedContext={trackedContext} onAnalyze={setManual} hasMatchingResume={!!resumeReview} onMatchOptions={()=>{setModeSafe("explore");requestAnimationFrame(()=>{const detail=document.getElementById("opportunity-profile-details");if(detail)detail.open=true;document.getElementById("opportunity-resume")?.focus();});}}/>{manual&&<OpportunityMatch key={manual.title+"|"+manual.description+"|"+manual.company} job={manual} candidate={ownCandidate} internship={internship} account={account} trackedContext={trackedContext} openInitially/>}</section>
 </div></div>
}
