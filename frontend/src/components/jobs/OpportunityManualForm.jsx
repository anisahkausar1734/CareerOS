import {useState,useRef} from "react";
import axios from "axios";
import {ClipboardList,FileText,Link2,Paperclip,Search,X} from "lucide-react";
import {API_ORIGIN,IS_HOSTED_BUILD,hostedFeatureUnavailable} from "../../config/apiOrigin.js";
import {getAccount} from "../../services/session.js";
import {pdfSourceError,safeEditableSource,EDITABLE_ENDPOINT} from "../../utils/refinementPdf.js";
import {trackedManualValues} from "../../utils/trackedOpportunityHandoff.js";
import {journeyTextError} from "../../utils/journeyInputs.js";
import {safeApplyUrl} from "./opportunityUtils.js";
import {ManualOpportunityPicker,ManualOpportunityConfirmation} from "./ManualOpportunityPicker.jsx";
import {manualLabelError,manualMetadataError,requirementsQualityError,updateOpportunityField} from "../../utils/opportunityManualQuality.js";
const initial={title:"",company:"",location:"",workMode:"",description:"",applyLink:"",purpose:"",manualMetadataConfirmed:false};
const label="grid gap-1.5 text-sm font-semibold";
const field="w-full rounded-xl border border-slate-200 bg-white p-2.5 font-normal min-w-0";
export default function OpportunityManualForm({account,internship,onAnalyze,onMatchOptions,hasMatchingResume=false,trackedContext=null}){
 const [values,setValues]=useState(()=>trackedContext?{...trackedManualValues(trackedContext),manualMetadataConfirmed:true}:initial),[file,setFile]=useState(null),[doc,setDoc]=useState(""),[notice,setNotice]=useState(""),[busy,setBusy]=useState(false),[error,setError]=useState("");
 const generation=useRef(0),input=useRef(null),active=useRef(false);
 const change=(key,value)=>{setValues(old=>updateOpportunityField(old,key,value));setError("");onAnalyze(null);};
 function remove(){onAnalyze(null);setError("");generation.current++;setFile(null);setDoc("");setNotice("");setBusy(false);if(input.current)input.current.value="";}
 async function choose(event){const f=event.target.files?.[0];remove();const token=generation.current;if(!f)return;if(f.name.toLowerCase().endsWith(".txt")&&f.size<=20000){setFile(f);return}if(IS_HOSTED_BUILD){setNotice("PDF reading is disabled in the hosted pilot. Paste text or attach a plain-text file.");return;}const issue=await pdfSourceError(f);if(token!==generation.current||account!==getAccount())return;if(issue){setNotice(issue);return;}setFile(f)}
 async function read(){
  if(!file||active.current)return;const token=++generation.current;active.current=true;setBusy(true);setDoc("");setNotice("");
  try{let text;if(file.name.toLowerCase().endsWith(".txt"))text=await file.text();else{
    if(IS_HOSTED_BUILD)throw Error("disabled");const form=new FormData();form.append("file",file,"requirements.pdf");
    const {data}=await axios.post(API_ORIGIN+EDITABLE_ENDPOINT,form,{timeout:20000});const source=safeEditableSource(data);if(!source||source.status!=="READY")throw Error("unreadable");text=source.text;
  }
  if(token!==generation.current||account!==getAccount())return;
  if(typeof text!=="string"||!text.trim()||text.length>5000||journeyTextError(text,{max:5000,multiline:true}))throw Error("invalid");
  setDoc(text);setNotice("Document text is ready. Review it before analyzing.");
  }catch{if(token===generation.current&&account===getAccount())setNotice("Could not read a complete, supported document of up to 5,000 characters. Paste the relevant requirements instead.")}
  finally{active.current=false;if(token===generation.current)setBusy(false);}
 }
 function submit(e){e.preventDefault();const {title,company,location,description,applyLink}=values;
  const issue=manualLabelError(title,"Opportunity title",true)||manualLabelError(company,"Company")||manualLabelError(location,"Location")||requirementsQualityError([description.trim(),doc].filter(Boolean).join("\n"),{required:true})||(applyLink&&!safeApplyUrl(applyLink)?"Enter a safe public HTTPS application link.":null)||manualMetadataError(values);
  if(issue){setError(issue);return}setError("");onAnalyze({...values,title:title.trim(),company:company.trim()||"Company not specified",description:[description.trim(),doc].filter(Boolean).join("\n"),source:"Student-provided opportunity",publisher:"Student-provided listing",employmentType:internship?"INTERN":null,manual:true,applyLink:safeApplyUrl(applyLink)||null});
 }
 return <form onSubmit={submit} noValidate className="career-panel rounded-2xl bg-white border border-slate-200 p-5 space-y-4">
 <div className="flex gap-3 items-start"><ClipboardList className="text-[#7367F0] shrink-0"/><div><h2 className="text-xl font-bold">Analyze an Opportunity</h2><p className="text-sm text-slate-600 mt-1">Paste a job or internship description to see how it matches your profile.</p><p className="text-sm text-slate-600">Check eligibility, skill gaps and what to improve before applying.</p></div></div>
 {trackedContext&&<section className="resume-review-signal" aria-label="Imported tracker application"><h3>Existing tracked application</h3><p>{trackedContext.company} · {trackedContext.title} · {({INTERNSHIP:"Internship",JOB:"Job",OTHER:"Other opportunity",UNKNOWN:"Type not recorded"})[trackedContext.type]}</p>{trackedContext.recordedSource&&<p className="text-sm">Recorded source: {trackedContext.recordedSource} (not independently verified).</p>}<p className="text-sm">The saved context is editable. Analyze when ready; nothing is fetched or updated automatically. Saving requirements is a separate explicit action. To remove saved requirements, use the application’s Tracker editor.</p></section>}
 <div className="grid sm:grid-cols-2 gap-3"><ManualOpportunityPicker kind="title" label="Opportunity title" value={values.title} onChange={v=>change("title",v)}/><ManualOpportunityPicker kind="company" label="Company / organization (optional)" value={values.company} onChange={v=>change("company",v)}/><ManualOpportunityPicker kind="location" label="Location (optional)" value={values.location} onChange={v=>change("location",v)}/><label className={label}>Work mode (optional)<select className={field} value={values.workMode} onChange={e=>change("workMode",e.target.value)}><option value="">Not documented</option><option>Remote</option><option>Hybrid</option><option>Onsite</option></select></label><label className={label}>Opportunity type<select className={field} value={values.purpose} onChange={e=>change("purpose",e.target.value)}><option value="">Not specified</option>{(internship?["Technical internship","Research internship","Industrial training","Core engineering internship","Startup internship"]:["Fresher job","Graduate engineer trainee","Experienced job","Part-time job","Research position","Apprenticeship"]).map(x=><option key={x}>{x}</option>)}</select></label>
 <label className={label}><span className="flex gap-1 items-center"><Link2 size={15}/> Application HTTPS link (optional)</span><input className={field} type="url" maxLength={3500} value={values.applyLink} onChange={e=>change("applyLink",e.target.value)}/></label></div>
 <ManualOpportunityConfirmation values={values} onChange={change}/>
 <label className={label} htmlFor="manual-opportunity-requirements"><span>Opportunity requirements</span><textarea id="manual-opportunity-requirements" className={field+" resize-y min-h-24"} rows={4} maxLength={5000} placeholder="Paste the job description, eligibility, responsibilities or placement circular…" value={values.description} onChange={e=>change("description",e.target.value)}/></label>
 <div className="border rounded-xl p-3 space-y-2"><label className="flex gap-2 items-center text-sm font-semibold"><Paperclip size={16}/> Attach a document (optional)<input className="max-w-full text-xs" ref={input} type="file" accept={IS_HOSTED_BUILD?".txt":".pdf,.txt"} onChange={choose}/></label>{file&&<div className="flex flex-wrap items-center gap-2 text-sm"><FileText size={16}/><span className="break-all">{file.name}</span><button type="button" className="resume-review-button" onClick={read} disabled={busy||!!doc}>{busy?"Reading…":"Read document"}</button><button type="button" className="resume-review-button" onClick={remove} aria-label="Remove document"><X size={16}/></button></div>}{notice&&<p role="status" className="text-sm">{notice}</p>}{doc&&<label className={label}>Review extracted requirements<textarea className={field+" resize-y"} rows={4} maxLength={5000} value={doc} onChange={e=>{setDoc(e.target.value);setError("");onAnalyze(null);}}/></label>}<p className="text-xs text-slate-500">Use only information you may share. {IS_HOSTED_BUILD?"Paste or TXT only in the closed pilot.":"Text PDF or TXT. PDF is processed privately, not stored."} The link is a reference, not automatically fetched.</p></div>
 {error&&<p role="alert" className="text-red-700">{error}</p>}
 <div className="flex flex-wrap items-center gap-3"><button className="resume-review-button resume-review-primary" disabled={busy}><Search size={17}/> Analyze opportunity</button>{!hostedFeatureUnavailable("opportunity-manual")&&onMatchOptions&&<button type="button" className="text-sm font-semibold text-[#7367F0] underline-offset-2 hover:underline" onClick={onMatchOptions}>{hasMatchingResume?"Change matching Resume":"Choose matching Resume (optional)"}</button>}<span className="text-xs text-slate-500">No search credits used.</span></div>
 </form>
}
