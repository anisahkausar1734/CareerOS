import { useEffect, useState, useRef } from "react";
import { useNavigate } from "react-router-dom";
import axios from "axios";
import { FileSearch, Target, CheckCircle2, AlertCircle, Download, RefreshCw, Upload, BookOpen, ArrowRight, Trash2, GraduationCap, Lightbulb, ClipboardList, User, FileText } from "lucide-react";
import { API_ORIGIN, IS_HOSTED_BUILD } from "../config/apiOrigin.js";
import { getIdentity } from "../services/session.js";
import {displayPercent,resumePresentation} from "../utils/resumePresentation.js";

const endpoint=`${API_ORIGIN}/api/resume-analysis/me`;
const card="career-panel bg-white rounded-2xl border border-[#ECECF6] p-5 shadow-sm";
const btn="px-4 py-2 rounded-xl font-semibold border border-[#E2DFF5] flex items-center justify-center gap-2 disabled:opacity-50 text-sm";
const fmt=n=>displayPercent(n)==null?"Not assessed":n+"%";
function Ring({value,label,size=86}){
  const score=displayPercent(value), circumference=2*Math.PI*34;
  return <div className="relative shrink-0" style={{width:size,height:size}} role="img" aria-label={label+": "+fmt(score)}>
    <svg viewBox="0 0 84 84" className="w-full h-full" aria-hidden="true">
      <circle cx="42" cy="42" r="34" fill="none" stroke="#ECECF3" strokeWidth="7"/>
      {score!=null&&<circle cx="42" cy="42" r="34" fill="none" stroke="#7367F0" strokeWidth="7" strokeLinecap="round" strokeDasharray={circumference} strokeDashoffset={circumference*(1-score/100)} transform="rotate(-90 42 42)"/>}
    </svg>
    <div className="absolute inset-0 grid place-content-center text-center px-2"><strong className={score==null?"text-lg text-slate-400":"text-xl font-bold text-slate-900"}>{score==null?"—":score+"%"}</strong></div>
  </div>;
}
function Heading({icon:Icon,title,tone="text-[#7367F0] bg-[#F1EEFF]"}){
  return <h2 className="font-bold flex items-center gap-2 text-[16px]"><span className={"rounded-lg p-2 "+tone}><Icon size={17}/></span>{title}</h2>;
}
function Metric({title,value,caption}){
  return <section className="career-panel bg-white rounded-2xl border border-[#ECECF6] p-4 text-center flex flex-col items-center gap-1"><p className="font-semibold text-xs">{title}</p><Ring value={value} label={title}/><p className="text-xs text-slate-500">{displayPercent(value)==null?"Not assessed":caption}</p>{displayPercent(value)==null&&<p className="text-[11px] text-slate-400">{caption}</p>}</section>;
}
function Lines({items,empty,tone="neutral"}){
  const Icon=tone==="good"?CheckCircle2:tone==="gap"?AlertCircle:ArrowRight;
  const color=tone==="good"?"text-emerald-600":tone==="gap"?"text-amber-600":"text-[#7367F0]";
  return items?.length?<ul className="mt-3 space-y-2.5">{items.map((item,i)=><li key={i} className="flex gap-2 items-start text-sm text-slate-700 break-words"><Icon size={15} className={color+" shrink-0 mt-0.5"}/><span>{item}</span></li>)}</ul>:<p className="mt-3 text-sm text-slate-500">{empty}</p>;
}
function Tags({items,empty,tone="bg-violet-50 text-violet-800"}){
  return items?.length?<div className="mt-2 flex flex-wrap gap-1.5">{items.map((item,i)=><span key={i} className={"px-2 py-1 rounded-lg text-xs break-all "+tone}>{item}</span>)}</div>:<p className="mt-2 text-xs text-slate-500">{empty}</p>;
}
function download(blob,name){const url=URL.createObjectURL(blob);const a=document.createElement("a");a.href=url;a.download=name;a.click();setTimeout(()=>URL.revokeObjectURL(url),1000);}
export default function ResumeCenterPage(){
  const navigate=useNavigate();
  const fileInput=useRef(null);
  const [data,setData]=useState(null),[loading,setLoading]=useState(true),[busy,setBusy]=useState(false),[error,setError]=useState(""),[notice,setNotice]=useState(""),[file,setFile]=useState(null);
  async function load(post=false){
    setLoading(true);setData(null);setError("");setNotice("");
    try{const r=post?await axios.post(endpoint,{}):await axios.get(endpoint);setData(r.data);return true;}
    catch(e){setError(e.response?.status===401?"Please sign in again.":"Review could not be loaded. Try again when the service is available.");return false;}
    finally{setLoading(false);}
  }
  useEffect(()=>{load();},[]);
  async function upload(){
    if(IS_HOSTED_BUILD||!file||busy)return;
    if(file.size>2*1024*1024||!file.size||file.type!=="application/pdf"){setError("Choose a nonempty PDF up to 2 MB.");return;}
    if(!window.confirm("This upload may replace the current PDF and extracted text, and remove retired generated résumé-related caches from the active database? Download your current PDF first if you want a copy. Your other records, downloaded files and backups are not erased."))return;
    setBusy(true);setError("");setNotice("");
    try{const form=new FormData();form.append("email",getIdentity("email"));form.append("file",file);await axios.post(`${API_ORIGIN}/api/resumes/upload`,form);setFile(null);if(fileInput.current)fileInput.current.value="";const refreshed=await load();setNotice(refreshed?"Your current PDF and extracted text were saved; retired generated résumé-related caches were cleared and the review was refreshed.":"Your current PDF and extracted text were saved and retired generated résumé-related caches cleared, but review refresh failed. Retry the review.");}
    catch(e){setError("Upload failed. Use a readable, unencrypted text-based PDF of up to 10 pages and 2 MB.");}
    finally{setBusy(false);}
  }
  async function original(){
    setBusy(true);setError("");
    try{const r=await axios.get(`${API_ORIGIN}/api/resumes/file`,{responseType:"blob"});download(r.data,"resume.pdf");}
    catch{setError("Download failed. Refresh your resume and retry.");}finally{setBusy(false);}
  }
  async function remove(){
    if(!window.confirm(hasResume?"Delete the current PDF, its extracted text and retired generated résumé-related caches from the active database? This cannot erase your other records, older manually entered interview content, downloads or backups.":"Clear any remaining retired generated résumé-related records in the active database? This does not delete your profile, projects, tracker, local roadmap progress, manually entered interview history, downloads or backups."))return;
    setBusy(true);setError("");
    try{await axios.delete(`${API_ORIGIN}/api/resumes/${encodeURIComponent(getIdentity("email"))}`);const refreshed=await load();setNotice(refreshed?"Current PDF, extracted text and retired generated résumé-related caches were removed from the active database.":"PDF, extracted text and retired generated résumé-related cache deletion confirmed, but review reload failed. Refresh again.");}catch{setError("Deletion was not confirmed. Refresh and retry.");}finally{setBusy(false);}
  }
  function report(){
    const lines=["CareerOS — Local Resume Review",data.summary,"Target: "+(data.targetRole||"Not selected"),"Checklist: "+fmt(data.reviewScore),"Role mentions: "+fmt(data.roleCoverage),"Profile skill mentions: "+fmt(data.profileCoverage),...data.checklist.map(c=>(c.found?"Found: ":"Not found: ")+c.title+" — "+c.guidance),"Role terms detected: "+data.roleMentions.join(", "),"Role terms not detected: "+data.roleNotFound.join(", "),"Declared terms detected: "+data.profileMentions.join(", "),"Declared terms not detected: "+data.profileNotFound.join(", "),data.narrative,"Next milestone: "+data.nextMilestone];
    download(new Blob([lines.join("\n")],{type:"text/plain;charset=utf-8"}),"careeros-resume-review.txt");
  }
  const view=resumePresentation(data),ready=view.ready,hasResume=Boolean(data?.uploadedAt||data?.status==="READY");
  const [guideOpen,setGuideOpen]=useState(false);
  const guideRef=useRef(null);
  function openGuide(){setGuideOpen(true);setTimeout(()=>guideRef.current?.scrollIntoView({behavior:"smooth",block:"start"}),60);}
  return <><main className="career-workspace md:ml-72 min-h-screen bg-[#FAF9FC] text-[#171B31]"><div className="career-content p-4 md:p-7 max-w-[1400px] mx-auto space-y-4">
    <header className="flex flex-wrap justify-between gap-4 items-center">
      <div><h1 className="text-3xl font-bold tracking-tight">Resume Analysis</h1><p className="text-sm mt-2 text-slate-600">Local, evidence-based review of what your resume communicates.</p></div>
      <div className="flex flex-wrap gap-2"><button disabled={busy||loading} onClick={()=>load(true)} className={btn+" bg-white text-[#7367F0]"}><RefreshCw size={16}/>Reanalyze Resume</button><button disabled={!ready||busy||loading} onClick={report} className={btn+" bg-[#7367F0] text-white"}><Download size={16}/>Download Report</button></div>
    </header>
    <section className="rounded-[22px] border border-[#E8E4F7] bg-gradient-to-br from-[#F6F2FF] via-white to-[#EDE9FF] p-5 md:p-7">
      <div className="grid lg:grid-cols-[auto_1fr_1fr_1.5fr_auto] gap-5 items-center">
        <div className="w-24 h-24 rounded-full bg-white border border-[#ECECF6] grid place-items-center shadow-sm"><FileSearch size={42} strokeWidth={1.6} className="text-[#7367F0]"/></div>
        <div><p className="font-semibold text-sm">Document Review Score</p><p className="text-4xl font-bold mt-2">{ready?data.reviewScore:"—"} <span className="text-sm font-normal text-slate-500">/ 100</span></p><p className="text-sm text-violet-700 font-medium mt-1">{ready?view.found+" of "+view.total+" text signals detected":IS_HOSTED_BUILD?"No review available":"Upload to review"}</p><div className="mt-3 h-1.5 rounded-full bg-violet-100"><div className="h-full rounded-full bg-[#7367F0]" style={{width:(ready?displayPercent(data.reviewScore)??0:0)+"%"}}/></div></div>
        <div><p className="font-semibold text-sm">Review Scope</p><p className="font-bold text-xl text-[#7367F0] mt-2">Text evidence</p><p className="text-xs text-slate-500 mt-1">Five checklist signals • No AI</p><div className="mt-2 flex gap-1.5">{Array.from({length:5},(_,i)=><span key={i} className={"rounded-full w-2.5 h-2.5 "+(ready&&i<view.found?"bg-[#7367F0]":"bg-slate-200")}/>)}</div></div>
        <div><p className="font-semibold text-sm">One-line verdict</p><p className="text-sm mt-2 leading-relaxed">{ready?(view.found===view.total?"All checklist signals detected. Review actual evidence and accuracy.":view.found+" checklist signals detected; review remaining document gaps."):"No document score until a readable PDF is available."}</p></div>
        <div className="hidden xl:grid place-items-center w-24 h-24 rounded-3xl bg-white/70 ring-1 ring-violet-100 rotate-6 shadow-md"><ClipboardList size={46} strokeWidth={1.5} className="text-[#8B7CF8]"/></div>
      </div>
      <div className="mt-5"><h2 className="font-bold text-sm">Executive Summary</h2><p className="text-sm text-slate-700 leading-relaxed mt-2">{ready?data.summary:IS_HOSTED_BUILD?"Uploads are closed in this pilot; refine a local synthetic text draft instead.":"Upload a text-based PDF to compare visible document signals with your selected role and declared skills."}</p></div>
    </section>
    <section className="rounded-xl bg-[#F5F3FA] border border-[#ECECF6] px-4 py-2.5 flex flex-wrap justify-between gap-2 text-xs text-slate-600"><span>{data?.uploadedAt?"PDF uploaded "+new Date(data.uploadedAt).toLocaleString():"No uploaded PDF recorded"} {ready&&<span className="inline-flex ml-2 bg-emerald-50 text-emerald-700 rounded-full px-2 py-1">✓ Current inputs reviewed</span>}</span><span>{data?.version?"Review version: "+data.version:"Private PDF • No external AI"}</span></section>
    <section className={card}><div className="flex flex-wrap justify-between gap-2 items-center"><Heading icon={FileText} title="Your private resume"/><p className="text-xs text-slate-500">Text-based PDF • ≤ 2 MB • ≤ 10 pages</p></div>
      {IS_HOSTED_BUILD?<p role="note" className="mt-3 rounded-xl bg-amber-50 p-3 text-sm text-amber-900">PDF uploads are disabled in the closed synthetic pilot. Use the local text drafting tool below. Do not enter personal data.</p>:<div className="mt-3 flex flex-wrap gap-2 items-center">
        <label className="text-xs font-semibold">Choose PDF<input ref={fileInput} type="file" accept="application/pdf,.pdf" disabled={busy||loading} onChange={e=>setFile(e.target.files?.[0]||null)} className="block mt-1 text-sm max-w-xs"/></label>
        <button disabled={!file||busy||loading} onClick={upload} className={btn+" text-white bg-[#7367F0]"}><Upload size={16}/>{hasResume?"Replace PDF":"Upload PDF"}</button>
      </div>}
        {hasResume&&<div className="mt-3 flex flex-wrap gap-2"><button disabled={busy||loading} onClick={original} className={btn}><Download size={16}/>Download PDF</button><button disabled={busy||loading} onClick={remove} className={btn+" text-red-700"}><Trash2 size={16}/>Delete PDF</button></div>}
        {!IS_HOSTED_BUILD&&!hasResume&&data?.status==="RESUME_REQUIRED"&&<div className="mt-3"><p className="text-xs text-slate-600">No current PDF is stored. If you used an older version of CareerOS, generated résumé-related records may remain.</p><button disabled={busy||loading} onClick={remove} className={btn+" mt-2 text-red-700"}><Trash2 size={16}/>Clear old résumé-related records</button></div>}
      <div className="rounded-xl bg-[#F8F7FD] p-4 text-xs mt-3 text-slate-600 space-y-2"><p><strong>What is stored:</strong> Your uploaded PDF and its extracted text are stored in the configured CareerOS database, tied to your signed-in account. Scanned images are not analyzed. The current checklist is computed on the server; it does not send the PDF to an external AI provider.</p><p><strong>Replace or delete:</strong> Successful replacement overwrites the current PDF and extracted text; deletion removes them. Both remove retired generated résumé-related caches in the active database. Your separately entered profile, projects, roadmap progress, tracker, and manually entered interview history are not erased. Previously downloaded files, older backups, and prior third-party copies cannot be erased by these actions.</p><p>Do not upload student IDs, government ID numbers, home addresses, or unnecessary personal information. Keep PDF and report downloads private.</p></div><button onClick={()=>navigate("/resume-refinement")} className={btn+" mt-3 bg-white text-[#7367F0]"}>Edit a local text draft →</button>
    </section>
    {loading&&<section className={card} role="status">Reviewing your current PDF and profile…</section>}
    {error&&<p role="alert" className="p-4 bg-red-50 text-red-800 rounded-xl">{error}</p>}
    {notice&&<p role="status" className="p-4 bg-violet-50 rounded-xl">{notice}</p>}
    {data&&!ready&&<section className={card}><h2 className="font-bold">Review not available yet</h2><p className="mt-2 text-sm">{data.message}</p></section>}
    {ready&&<>
      <div className="grid grid-cols-2 md:grid-cols-3 xl:grid-cols-5 gap-3">{view.metrics.map(metric=><Metric key={metric.title} {...metric}/>)}</div>
      <div className="grid lg:grid-cols-2 gap-4">
        <section className={card}><Heading icon={User} title="Resume Identity and Role Coverage"/>
          <div className="grid grid-cols-[1fr_auto_1fr] items-center gap-3 mt-5 text-center">
            <div className="text-xs"><div className="font-semibold mb-2">Current document</div><p className="text-slate-600">{view.roleFound} reviewed role terms detected</p></div>
            <Ring value={data.roleCoverage} label="Role term coverage" size={100}/>
            <div className="text-xs"><div className="text-emerald-700 font-semibold mb-2">Desired role</div><p className="text-slate-600 break-words">{data.targetRole||"Not selected"}</p></div>
          </div>
          <div className="rounded-xl bg-[#F8F7FD] p-4 mt-4"><h3 className="font-semibold text-sm text-[#6B5CF6]">Role evidence gap</h3>{data.roleCoverage==null?<p className="mt-2 text-xs text-slate-600">No reviewed rubric for your target. <button onClick={()=>navigate("/profile/edit")} className="text-[#7367F0] underline">Edit profile</button></p>:<><p className="mt-2 text-xs text-slate-600">{view.roleMissing} reviewed role terms not detected. Add a term only if you can demonstrate the skill.</p><Tags items={data.roleMentions} empty="No role terms detected." tone="bg-emerald-50 text-emerald-800"/><Tags items={data.roleNotFound} empty="No role terms missing in the rubric." tone="bg-amber-50 text-amber-800"/></>}</div>
        </section>
        <section className={card}><Heading icon={ClipboardList} title="Document Evidence Perspective"/>
          <div className="grid grid-cols-3 gap-2 mt-5">{view.checks.filter(c=>["Education heading","Project or experience heading","Evidence/action wording"].includes(c.title)).map((c,i)=><div key={c.title} className={["rounded-xl bg-[#F6F3FF] p-3","rounded-xl bg-[#FFF9F0] p-3","rounded-xl bg-[#F8F3FA] p-3"][i]}><p className="text-xs font-semibold min-h-8">{c.title}</p><p className={"text-sm mt-4 font-bold "+(c.found?"text-emerald-700":"text-amber-700")}>{c.found?"Detected":"Not detected"}</p><p className="text-[11px] mt-2 text-slate-600">Literal text signal</p></div>)}</div>
          <div className="mt-4 rounded-xl bg-[#F5F3FE] p-4 flex gap-3 items-start"><Lightbulb size={23} className="text-[#7367F0] shrink-0"/><div><h3 className="text-sm font-bold text-[#6B5CF6]">Improvement opportunity</h3><p className="text-xs text-slate-600 mt-2 leading-relaxed">Document your own implementation, tests and measurable results. No recruiter opinion, confidence level or hiring probability is inferred.</p></div></div>
        </section>
      </div>
      <div className="grid lg:grid-cols-2 gap-4">
        <section className={card}><Heading icon={CheckCircle2} title="Top Strengths" tone="bg-emerald-50 text-emerald-700"/><Lines items={data.strengths} empty="No checklist signal detected." tone="good"/></section>
        <section className={card}><Heading icon={AlertCircle} title="Resume Gaps" tone="bg-amber-50 text-amber-700"/><Lines items={data.gaps} empty="All five checklist signals found. Review substance and accuracy yourself." tone="gap"/></section>
      </div>
      <div className="grid lg:grid-cols-3 gap-4">
        <section className={card}><Heading icon={GraduationCap} title="Stage Evaluation"/><dl className="text-sm mt-4 space-y-3"><div><dt className="text-xs text-[#7367F0]">Current academic stage</dt><dd className="mt-0.5 font-semibold">{data.academicStage}</dd></div><div><dt className="text-xs text-[#7367F0]">Expected resume level</dt><dd className="mt-0.5 text-slate-600">Not assessed</dd></div><div><dt className="text-xs text-[#7367F0]">Current evidence level</dt><dd className="mt-0.5 text-slate-600">{view.found} of {view.total} checklist signals</dd></div><div><dt className="text-xs text-[#7367F0]">Stage comparison</dt><dd className="mt-0.5 text-slate-600">No year-level benchmark is applied.</dd></div></dl></section>
        <section className={card}><Heading icon={BookOpen} title="Resume Narrative"/><p className="text-sm mt-4 leading-relaxed text-slate-600">{data.narrative}</p><p className="mt-3 text-xs text-slate-500">Short labels such as C and R may be ambiguous; extraction and wording can cause missed matches.</p></section>
        <section className={card}><Heading icon={Target} title="Skills Snapshot"/><div className="flex gap-3 items-center mt-4"><Ring value={data.profileCoverage} label="Declared skill term coverage" size={105}/><ul className="text-xs space-y-2 flex-1"><li className="rounded-lg bg-emerald-50 p-2 flex justify-between gap-1">Detected declared terms<strong>{view.declaredFound}</strong></li><li className="rounded-lg bg-amber-50 p-2 flex justify-between gap-1">Not detected<strong>{view.declaredMissing}</strong></li><li className="rounded-lg bg-violet-50 p-2 flex justify-between gap-1">Role terms not detected<strong>{view.roleMissing}</strong></li></ul></div><Tags items={data.profileMentions} empty="No declared skills detected." tone="bg-emerald-50 text-emerald-800"/><Tags items={data.profileNotFound} empty="No unmentioned declared terms identified." tone="bg-amber-50 text-amber-800"/>{data.profileCoverage==null&&<button onClick={()=>navigate("/profile/edit")} className="text-[#7367F0] text-xs underline mt-2">Add practiced skills</button>}<button onClick={()=>navigate("/skill-gap")} className="mt-4 text-sm font-semibold text-[#7367F0] flex items-center gap-2">View Full Skill Gap <ArrowRight size={15}/></button></section>
      </div>
      <div className="grid md:grid-cols-2 xl:grid-cols-4 gap-3">
        <section className={card}><Heading icon={Lightbulb} title="Key Insights"/><Lines items={[view.found+" checklist signals detected",view.roleFound+" role terms detected",view.declaredFound+" declared skill terms detected"]} empty="No evidence."/></section>
        <section className={card}><Heading icon={ClipboardList} title="Missing Components"/><Lines items={data.gaps} empty="No checklist signal missing. Review content."/></section>
        <section className={card}><Heading icon={Target} title="Next Milestone"/><p className="text-sm mt-3 leading-relaxed text-slate-600">{data.nextMilestone}</p></section>
        <section className={card}><Heading icon={ArrowRight} title="Career Direction"/><p className="text-sm mt-3 leading-relaxed text-slate-600">Target: {data.targetRole||"Not selected"}. Use your learning plan and demonstrable project evidence, not a predicted placement timeline.</p><button onClick={()=>navigate("/roadmap")} className="text-xs font-semibold text-[#7367F0] mt-3">Open Career Roadmap →</button></section>
      </div>
      <section className="rounded-2xl border border-[#E8E4F7] bg-gradient-to-r from-[#F4F0FF] to-[#EFEBFF] p-5 flex flex-wrap justify-between items-center gap-4"><div className="flex gap-4 items-center"><div className="rounded-xl bg-white p-4 text-[#7367F0]"><BookOpen size={30}/></div><div><p className="text-xs uppercase font-bold text-[#7367F0]">Next step</p><h2 className="text-xl font-bold mt-1">Get Your Personalized Resume Guide</h2><p className="text-sm text-slate-600 mt-1">See how to improve the document using your actual review evidence.</p></div></div><div className="flex flex-wrap gap-2"><button onClick={()=>navigate("/ats")} className={btn+" text-[#7367F0] bg-white"}>ATS Preparation →</button><button onClick={()=>navigate("/resume-refinement")} className={btn+" bg-white text-[#7367F0]"}>Open Resume Refinement →</button><button onClick={openGuide} className={btn+" bg-[#7367F0] text-white"}>Continue to Resume Guide <ArrowRight size={16}/></button></div></section>
      {guideOpen&&<section ref={guideRef} className={card+" scroll-mt-5"}><Heading icon={ClipboardList} title="Your Resume Improvement Guide"/><p className="text-sm mt-3 text-slate-600">Apply only improvements that accurately describe your work. This is a local checklist-based guide, not automated rewriting or AI refinement.</p><div className="grid lg:grid-cols-2 gap-4 mt-4"><div><h3 className="font-semibold">Document checklist</h3><ul className="divide-y divide-[#ECECF6] mt-2">{view.checks.map(c=><li key={c.title} className="py-3 flex justify-between gap-3 text-sm"><div><strong>{c.title}</strong><p className="text-xs text-slate-600 mt-1">{c.guidance}</p></div><span className={c.found?"text-emerald-700 shrink-0 text-xs":"text-amber-700 shrink-0 text-xs"}>{c.found?"Detected":"Not detected"}</span></li>)}</ul></div><div><h3 className="font-semibold">Skill and project evidence</h3><Lines items={data.profileNotFound?.map(s=>"If you genuinely practiced "+s+", show it in a specific project or task.")} empty="No declared terms missing; verify every claimed skill."/><p className="text-sm mt-4 text-slate-600">Use the pattern: action + implementation detail + verifiable result. Example structure: “Implemented [feature] using [technology]; tested [specific scenario].” Add metrics only when you actually measured them.</p><div className="flex flex-wrap gap-2 mt-4"><button className={btn+" text-[#7367F0]"} onClick={()=>navigate("/skill-gap")}>Review Skill Gaps</button><button className={btn+" text-[#7367F0]"} onClick={()=>navigate("/projects")}>Document Projects</button></div></div></div><div className="mt-4 rounded-xl bg-violet-50 p-4 text-sm"><strong>Next:</strong> {data.nextMilestone} Edit your original document, then upload the revised PDF and reanalyze. No PDF edits are made automatically.</div></section>}
    </>}
  </div></main></>;
}
