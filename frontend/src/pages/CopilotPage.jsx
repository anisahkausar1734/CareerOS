import {PageHeader,PageShell} from "../components/PageLayout.jsx";
import {questionInputError} from "../utils/journeyInputs.js";
import {useCallback,useEffect,useRef,useState,useSyncExternalStore} from "react";
import {Link,useLocation,useNavigate,useSearchParams} from "react-router-dom";
import {BarChart3,Bot,MessageSquare,Mic,ListChecks,Check,History,ArrowLeft} from "lucide-react";
import axios from "axios";
import {API_ORIGIN,IS_HOSTED_BUILD} from "../config/apiOrigin.js";
import CopilotCareerContext from "../components/copilot/CopilotCareerContext.jsx";
import CopilotGuidedWorkspace from "../components/copilot/CopilotGuidedWorkspace.jsx";
import "../styles/copilotWorkspace.css";
import {usePlanEvidence} from "../hooks/usePlanEvidence.js";
import {getAccount,subscribeAccount} from "../services/session.js";
import {copilotError} from "../utils/copilot.js";
import {COPILOT_ENDPOINT,guidanceSuggestions,guidanceRequest,guidanceMessage} from "../utils/unifiedCopilot.js";
import CareerInsights from "./CareerIntelligencePage";
import ExternalAiCopilot from "../components/copilot/ExternalAiCopilot.jsx";
import {aiFeatureSelector} from "../utils/aiFeatureUi.js";
import {getOpportunitySessionRevision} from "../utils/opportunityHandoff.js";
import {takeHomeCopilotQuestion} from "../utils/homeCopilotHandoff.js";
const outline="rounded-xl border border-[#E8E6EF] px-4 py-2 text-sm text-[#7367F0] font-semibold disabled:opacity-50";
function GuidancePanel({active,account,aiFeature,externalRef,homeDraftId}){
 const navigate=useNavigate();
 const [question,setQuestion]=useState(""),[messages,setMessages]=useState([]),[loading,setLoading]=useState(false);
 const pending=useRef(null),transcript=useRef(null),questionEditor=useRef(null);
 useEffect(()=>{if(!active||!homeDraftId)return;const draft=takeHomeCopilotQuestion(account,homeDraftId);if(draft){setQuestion(draft);questionEditor.current?.focus();}},[active,account,homeDraftId]);
 const questionError=question?questionInputError(question):"";
 useEffect(()=>()=>pending.current?.abort(),[]);
 useEffect(()=>{if(active&&(messages.length||loading)&&transcript.current)transcript.current.scrollTop=transcript.current.scrollHeight;},[active,messages,loading]);
 async function askCopilot(e){
   e?.preventDefault();if(pending.current)return;
   const request=guidanceRequest(question);if(!request)return;
   const controller=new AbortController();pending.current=controller;setLoading(true);
   setMessages(prev=>[...prev.slice(-38),{sender:"user",text:question.trim()}]);setQuestion("");
   try{
     const {data}=await axios.post(API_ORIGIN+COPILOT_ENDPOINT,{question:request.question},{signal:controller.signal});
     if(controller.signal.aborted||getAccount()!==account)return;
     const message=guidanceMessage(data,request);if(!message)throw Error("Invalid local response");
     setMessages(prev=>[...prev,message]);
   }catch(err){if(!controller.signal.aborted&&getAccount()===account)setMessages(prev=>[...prev,{sender:"error",text:copilotError(err)}]);}
   finally{if(pending.current===controller){pending.current=null;if(!controller.signal.aborted)setLoading(false)}}
 }
 return <div className="space-y-5">
 <div ref={externalRef}><ExternalAiCopilot key={aiFeature||"general"} active={true} account={account} requestedFeature={aiFeature}/></div>
 <section className="career-panel copilot-card"><h2><MessageSquare size={20}/> Local CareerOS conversation</h2><p className="copilot-subtitle">Ask about your career direction, learning, projects, Resume or applications. This local fallback uses reviewed topic guidance and current account evidence rather than generative AI. Repeat the topic for follow-ups.</p><div className="copilot-chips">{guidanceSuggestions.slice(0,5).map(({label,prompt})=><button type="button" disabled={loading} key={prompt} onClick={()=>setQuestion(prompt)}>{label}</button>)}</div><details><summary className="copilot-subtitle cursor-pointer">More suggested questions</summary><div className="copilot-chips mt-2">{guidanceSuggestions.slice(5).map(({label,prompt})=><button type="button" disabled={loading} key={prompt} onClick={()=>setQuestion(prompt)}>{label}</button>)}</div></details></section>
 <form onSubmit={askCopilot} className="career-panel copilot-card"><label htmlFor="copilot-question" className="block text-sm font-semibold mb-2">Ask a career question</label><textarea ref={questionEditor} id="copilot-question" aria-invalid={!!questionError} aria-describedby="copilot-question-feedback" rows={4} maxLength={500} value={question} disabled={loading} onChange={e=>setQuestion(e.target.value)} placeholder="Tell me what’s on your mind…" className="w-full border border-[#E8E6EF] rounded-xl p-4 resize-y"/>
 <div className="mt-4 flex flex-wrap gap-3 justify-between items-center"><button type="submit" disabled={loading||!question.trim()||!!questionError} className="bg-[#7367F0] text-white px-5 py-3 rounded-xl font-semibold disabled:opacity-50">{loading?"Reviewing…":"Ask Copilot"}</button><p id="copilot-question-feedback" className="text-xs text-slate-500" role={questionError?"alert":undefined}>{questionError||question.length+"/500 · Avoid credentials or sensitive details."}</p></div></form>
 <section className="career-panel copilot-card"><header className="flex flex-wrap items-center justify-between gap-3 mb-4"><h2 className="text-xl font-bold">Conversation</h2><div className="flex flex-wrap gap-2"><button type="button" className={outline} onClick={()=>navigate("/interview-prep")}>Interview Prep →</button><button type="button" className={outline} disabled={loading||(!messages.length&&!question)} onClick={()=>{setMessages([]);setQuestion("")}}>Clear conversation</button></div></header>
 <div ref={transcript} aria-live="polite" className="copilot-chat-transcript">
 {messages.length===0&&<div className="text-center py-4 copilot-subtitle"><Bot size={30} className="mx-auto text-[#7367F0]"/><h3 className="font-bold text-xl mt-3">Start a Conversation</h3><p className="text-sm mt-2">Choose a question above. Repeat the topic explicitly for follow-ups; this is local rule-based guidance, not a generative AI conversation.</p></div>}
 {messages.map((msg,i)=><article key={i} className={"copilot-chat-message "+msg.sender}><p className="font-semibold mb-2 text-sm">{msg.sender==="user"?"You":msg.sender==="error"?"Request not completed":"CareerOS Copilot · Local guidance"}</p><p className="whitespace-pre-line">{msg.text}</p>{msg.exercise&&<div className="mt-4 bg-white rounded-xl p-4 text-sm text-slate-700"><Mic size={17} className="text-indigo-600 mb-2"/><p className="whitespace-pre-line">{msg.exercise}</p></div>}{msg.evidence?.length>0&&<p className="mt-3 text-xs text-slate-600">Current evidence: {msg.evidence.join(" · ")}</p>}{msg.links?.length>0&&<div className="flex flex-wrap gap-2 mt-3">{msg.links.map(l=><button key={l.path} className={outline} onClick={()=>navigate(l.path)}>{l.label} →</button>)}</div>}{msg.supported===false&&<p className="mt-3 text-xs text-slate-500">Topic not covered. Try a suggested question.</p>}</article>)}
 {loading&&<p role="status" className="rounded-xl bg-slate-100 p-4 text-sm">Reviewing current local evidence…</p>}</div></section>
 </div>
}
function CopilotWorkspace({account}){
 const location=useLocation();
 const [params,setParams]=useSearchParams(),aiFeature=aiFeatureSelector(params.get("aiFeature")),insights=params.get("tab")==="insights",mode=params.get("mode")==="conversation"||params.get("mode")!=="guided"&&Boolean(aiFeature)?"conversation":"guided";
 const {state,evidence,pending,refresh}=usePlanEvidence(account.email,!insights);
 const [planCount,setPlanCount]=useState(0),externalRef=useRef(null),planAnchor=useRef(null);
 const onPlanCount=useCallback(n=>setPlanCount(n),[]);
 function select(next,openExternal=false){const newParams=new URLSearchParams(params);newParams.set("tab","guidance");newParams.set("mode",next);setParams(newParams);if(next==="conversation"&&openExternal)requestAnimationFrame(()=>{const details=externalRef.current?.querySelector("details.copilot-ai");if(details)details.open=true;});}
 function history(){select("conversation");requestAnimationFrame(()=>{const details=externalRef.current?.querySelector("details.copilot-ai");if(details){details.open=true;details.scrollIntoView({block:"start",behavior:"auto"});details.querySelector("summary")?.focus({preventScroll:true});}});}
 function showPlans(){select("guided");requestAnimationFrame(()=>planAnchor.current?.scrollIntoView({block:"start",behavior:"auto"}));}
 function showInsights(){const next=new URLSearchParams(params);next.set("tab","insights");setParams(next);}
 const profile=state.profile?.data;
 return <PageShell className="copilot-workspace min-h-screen" contentClassName="space-y-4">
 <PageHeader icon={Bot} title="Career Copilot" description="Personalized guidance for your next career move." actions={<><Link className="career-page-action" to="/career-explorer">Explore career paths</Link>{!IS_HOSTED_BUILD&&<button type="button" className="career-page-action" onClick={history}><History size={15}/> Previous conversations</button>}{planCount>0&&<button type="button" className="career-page-action" onClick={showPlans}><ListChecks size={15}/> View saved plans</button>}{insights?<button type="button" className="career-page-action" onClick={()=>select(mode)}><ArrowLeft size={15}/> Back to Copilot</button>:<button type="button" className="career-page-action" onClick={showInsights}><BarChart3 size={15}/> Career insights</button>}</>}/>
 <section hidden={insights} aria-label="Copilot interaction modes"><p className="copilot-subtitle mb-2">Choose how you want to work with Career Copilot.</p><div className="copilot-mode-grid">{[["guided",ListChecks,"Guided mode","Select a priority and receive a structured, personalized action plan."],["conversation",MessageSquare,"Conversation mode","Ask career-related questions naturally and receive contextual guidance."]].map(([id,Icon,label,description])=><button type="button" key={id} className="copilot-mode-card" aria-pressed={mode===id} onClick={()=>select(id,id==="conversation")}><Icon className="mode-icon"/>{mode===id&&<Check className="copilot-mode-active" size={18}/>}<strong>{label}</strong><span className="copilot-subtitle">{description}</span></button>)}</div></section>
 <section hidden={!insights}>{insights&&<CareerInsights onGuidance={()=>select("conversation",true)}/>}</section>
 <section hidden={insights||mode!=="guided"} aria-label="Guided mode workspace" className="space-y-4"><CopilotCareerContext profile={profile} evidence={evidence} pending={pending} profileError={state.profile?.error} onRefresh={refresh}/><CopilotGuidedWorkspace account={account} profile={profile} evidence={evidence} pending={pending} onPlanCount={onPlanCount} planAnchor={planAnchor} onRefreshContext={refresh} onConversation={()=>select("conversation",true)}/></section>
 <section hidden={insights||mode!=="conversation"} aria-label="Conversation mode workspace" className="space-y-4"><CopilotCareerContext profile={profile} evidence={evidence} pending={pending} profileError={state.profile?.error} onRefresh={refresh} compact/><GuidancePanel active={!insights&&mode==="conversation"} account={account} aiFeature={aiFeature} externalRef={externalRef} homeDraftId={location.state?.homeCopilotDraftId}/></section>
 </PageShell>
}
export default function CopilotPage(){
 const account=useSyncExternalStore(subscribeAccount,getAccount,getAccount),revision=useSyncExternalStore(subscribeAccount,getOpportunitySessionRevision,getOpportunitySessionRevision);
 return account?<CopilotWorkspace key={revision} account={account}/>:null;
}
