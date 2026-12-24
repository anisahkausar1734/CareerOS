import {useEffect,useRef,useState,useSyncExternalStore} from "react";
import {useNavigate,useSearchParams} from "react-router-dom";
import {BarChart3,Bot,MessageSquare,Mic} from "lucide-react";
import axios from "axios";
import {API_ORIGIN} from "../config/apiOrigin.js";
import NextStepCopilot from "../components/dashboard/NextStepCopilot.jsx";
import {usePlanEvidence} from "../hooks/usePlanEvidence.js";
import {getAccount,subscribeAccount} from "../services/session.js";
import {copilotError} from "../utils/copilot.js";
import {COPILOT_ENDPOINT,COPILOT_TABS,copilotTab,guidanceSuggestions,guidanceRequest,guidanceMessage} from "../utils/unifiedCopilot.js";
import CareerInsights from "./CareerIntelligencePage";
const card="career-panel bg-white rounded-3xl border border-[#E8E6EF] p-6";
const outline="rounded-xl border border-[#E8E6EF] px-4 py-2 text-sm text-[#7367F0] font-semibold disabled:opacity-50";
function GuidancePanel({active}){
 const navigate=useNavigate();
 const {state,evidence,pending:planPending,refresh}=usePlanEvidence(getAccount()?.email,active);
 const [question,setQuestion]=useState(""),[messages,setMessages]=useState([]),[loading,setLoading]=useState(false);
 const pending=useRef(null),transcript=useRef(null);
 useEffect(()=>()=>pending.current?.abort(),[]);
 useEffect(()=>{if(active&&(messages.length||loading)&&transcript.current)transcript.current.scrollTop=transcript.current.scrollHeight;},[active,messages,loading]);
 async function askCopilot(e){
   e?.preventDefault();if(pending.current)return;
   const request=guidanceRequest(question);if(!request)return;
   const controller=new AbortController();pending.current=controller;setLoading(true);
   setMessages(prev=>[...prev.slice(-38),{sender:"user",text:question.trim()}]);setQuestion("");
   try{
     const {data}=await axios.post(API_ORIGIN+COPILOT_ENDPOINT,{question:request.question},{signal:controller.signal});
     if(controller.signal.aborted)return;
     const message=guidanceMessage(data,request);if(!message)throw Error("Invalid local response");
     setMessages(prev=>[...prev,message]);
   }catch(err){if(!controller.signal.aborted)setMessages(prev=>[...prev,{sender:"error",text:copilotError(err)}]);}
   finally{if(pending.current===controller){pending.current=null;if(!controller.signal.aborted)setLoading(false)}}
 }
 return <div className="space-y-5">
 <NextStepCopilot profile={state.profile?.data} evidence={evidence} profileStatus={state.profile?.error} pending={planPending} onRefresh={refresh}/>
 <section className={card}><h2 className="text-xl font-bold">Personal guidance and practice</h2><p className="mt-2 text-sm text-slate-600">Ask about your profile, skill gaps, roadmap, resume, projects, applications or interview practice. Each question is independent and uses current account evidence. No recruiter predictions or unknown company information are invented.</p>
 <div className="grid sm:grid-cols-2 lg:grid-cols-3 gap-3 mt-4">{guidanceSuggestions.map(({label,prompt})=><button type="button" disabled={loading} key={prompt} onClick={()=>setQuestion(prompt)} className="text-left rounded-xl border border-[#E8E6EF] p-4 bg-violet-50/40 hover:border-[#7367F0] disabled:opacity-50 text-sm font-medium">{label}</button>)}</div></section>
 <form onSubmit={askCopilot} className={card}><label htmlFor="copilot-question" className="block text-sm font-semibold mb-2">Ask a career question</label><textarea id="copilot-question" rows={4} maxLength={500} value={question} disabled={loading} onChange={e=>setQuestion(e.target.value)} placeholder="Ask CareerOS Copilot…" className="w-full border border-[#E8E6EF] rounded-xl p-4 resize-y"/>
 <div className="mt-4 flex flex-wrap gap-3 justify-between items-center"><button type="submit" disabled={loading||!question.trim()} className="bg-[#7367F0] text-white px-5 py-3 rounded-xl font-semibold disabled:opacity-50">{loading?"Reviewing…":"Ask Copilot"}</button><p className="text-xs text-slate-500">{question.length}/500 · Avoid credentials or sensitive details.</p></div></form>
 <section className={card}><header className="flex flex-wrap items-center justify-between gap-3 mb-4"><h2 className="text-xl font-bold">Conversation</h2><div className="flex flex-wrap gap-2"><button type="button" className={outline} onClick={()=>navigate("/interview-prep")}>Interview Prep →</button><button type="button" className={outline} disabled={loading||(!messages.length&&!question)} onClick={()=>{setMessages([]);setQuestion("")}}>Clear conversation</button></div></header>
 <div ref={transcript} aria-live="polite" className="space-y-4 max-h-[36rem] overflow-y-auto">
 {messages.length===0&&<div className="text-center py-12 text-slate-600"><Bot size={46} className="mx-auto text-[#7367F0]"/><h3 className="font-bold text-xl mt-3">Start a Conversation</h3><p className="text-sm mt-2">Choose a question above. Repeat the topic explicitly for follow-ups; this is local rule-based guidance, not a generative AI conversation.</p></div>}
 {messages.map((msg,i)=><article key={i} className={"rounded-2xl p-4 break-words "+(msg.sender==="user"?"bg-[#7367F0] text-white":msg.sender==="error"?"bg-red-50 text-red-800 border border-red-100":"bg-[#F5F3F8] border border-[#E8E6EF]")}><p className="font-semibold mb-2 text-sm">{msg.sender==="user"?"You":msg.sender==="error"?"Request not completed":"CareerOS Copilot · Local guidance"}</p><p className="whitespace-pre-line">{msg.text}</p>{msg.exercise&&<div className="mt-4 bg-white rounded-xl p-4 text-sm text-slate-700"><Mic size={17} className="text-indigo-600 mb-2"/><p className="whitespace-pre-line">{msg.exercise}</p></div>}{msg.evidence?.length>0&&<p className="mt-3 text-xs text-slate-600">Current evidence: {msg.evidence.join(" · ")}</p>}{msg.links?.length>0&&<div className="flex flex-wrap gap-2 mt-3">{msg.links.map(l=><button key={l.path} className={outline} onClick={()=>navigate(l.path)}>{l.label} →</button>)}</div>}{msg.supported===false&&<p className="mt-3 text-xs text-slate-500">Topic not covered. Try a suggested question.</p>}</article>)}
 {loading&&<p role="status" className="rounded-xl bg-slate-100 p-4 text-sm">Reviewing current local evidence…</p>}</div></section>
 </div>
}
function CopilotWorkspace(){
 const [params,setParams]=useSearchParams(),tab=copilotTab(params.get("tab"));
 const refs=useRef({});
 function select(next,focus=false){if(!COPILOT_TABS.includes(next))return;setParams({tab:next});if(focus)refs.current[next]?.focus({preventScroll:true})}
 function keyboard(e){const i=COPILOT_TABS.indexOf(tab);let next;
 if(e.key==="ArrowLeft")next=COPILOT_TABS[(i+1)%2];else if(e.key==="ArrowRight")next=COPILOT_TABS[(i+1)%2];else if(e.key==="Home")next=COPILOT_TABS[0];else if(e.key==="End")next=COPILOT_TABS[1];else return;e.preventDefault();select(next,true)}
 return <main className="career-workspace min-h-screen bg-[#F5F3F8]"><div className="career-content p-4 md:p-8 max-w-7xl mx-auto space-y-5">
 <header className="career-hero bg-gradient-to-r from-[#7367F0] to-[#9D8DFF] text-white rounded-3xl p-8"><p className="uppercase tracking-wide text-sm font-semibold">Your career workspace</p><h1 className="text-3xl md:text-4xl font-bold mt-3 flex items-center gap-2"><Bot/> Career Copilot</h1><p className="mt-3 max-w-3xl">Understand your career evidence and get practical guidance from one place. Your resume, skill gap, roadmap, project portfolio and application tracker remain private to your account.</p><p className="mt-3 text-sm">Local, rule-based guidance · No outside AI · No hiring prediction. Conversations are temporary in this page and are never sent as history.</p></header>
 <div role="tablist" aria-label="Career Copilot views" className="flex flex-wrap gap-2 bg-white border border-violet-100 p-2 rounded-2xl">
 {COPILOT_TABS.map(t=>{const Icon=t==="insights"?BarChart3:MessageSquare;return <button key={t} ref={el=>{refs.current[t]=el}} id={"copilot-tab-"+t} role="tab" aria-selected={tab===t} aria-controls={"copilot-panel-"+t} tabIndex={tab===t?0:-1} onClick={()=>select(t)} onKeyDown={keyboard} className={"flex flex-1 min-w-[120px] justify-center gap-2 items-center rounded-xl px-4 py-3 text-sm font-semibold "+(tab===t?"bg-[#7367F0] text-white":"text-[#7367F0] hover:bg-violet-50")}><Icon size={18}/>{t==="insights"?"Insights":"Guidance"}</button>})}</div>
 <section id="copilot-panel-insights" role="tabpanel" aria-labelledby="copilot-tab-insights" hidden={tab!=="insights"}>{tab==="insights"&&<CareerInsights onGuidance={()=>select("guidance")}/>}</section>
 <section id="copilot-panel-guidance" role="tabpanel" aria-labelledby="copilot-tab-guidance" hidden={tab!=="guidance"}><GuidancePanel active={tab==="guidance"}/></section>
 </div></main>
}
export default function CopilotPage(){
 const account=useSyncExternalStore(subscribeAccount,getAccount,getAccount);
 return account?<CopilotWorkspace key={account.email}/>:null;
}
