import { useEffect,useRef,useState } from "react";
import { useNavigate } from "react-router-dom";
import axios from "axios";
import Sidebar from "../components/Sidebar";
import Topbar from "../components/Topbar";
import { API_ORIGIN } from "../config/apiOrigin.js";
import {copilotError} from "../utils/copilot.js";
import {MENTOR_ENDPOINT,mentorSuggestions,mentorRequest,mentorMessage} from "../utils/mentor.js";
function AICareerMentor(){
 const navigate=useNavigate();
 const [messages,setMessages]=useState([]),[prompt,setPrompt]=useState(""),[loading,setLoading]=useState(false);
 const pending=useRef(null),bottom=useRef(null);
 useEffect(()=>()=>pending.current?.abort(),[]);
 useEffect(()=>{if(messages.length||loading)bottom.current?.scrollIntoView({behavior:"smooth",block:"nearest"});},[messages,loading]);
 async function sendMessage(e){
  e?.preventDefault();if(pending.current)return;
  const request=mentorRequest(prompt);if(!request)return;
  const controller=new AbortController();pending.current=controller;setLoading(true);
  setMessages(prev=>[...prev.slice(-38),{sender:"user",text:prompt.trim()}]);setPrompt("");
  try{
   const {data}=await axios.post(API_ORIGIN+MENTOR_ENDPOINT,{question:request.question},{signal:controller.signal});
   if(controller.signal.aborted)return;
   const message=mentorMessage(data,request);if(!message)throw Error("No local response");
   setMessages(prev=>[...prev,message]);
  }catch(err){if(!controller.signal.aborted)setMessages(prev=>[...prev,{sender:"error",text:copilotError(err)}]);}
  finally{if(pending.current===controller){pending.current=null;if(!controller.signal.aborted)setLoading(false);}}
 }
 return <><Sidebar/><main className="md:ml-72 min-h-screen bg-[#F5F3F8]"><Topbar/><div className="p-4 md:p-8"><div className="max-w-6xl mx-auto">
  <section className="bg-gradient-to-r from-[#7367F0] to-[#9D8DFF] text-white rounded-3xl p-8 mb-8">
    <p className="uppercase tracking-wider text-sm text-white/80 mb-2">Career Intelligence</p><h1 className="text-3xl md:text-4xl font-bold mb-3">🤖 Career Mentor</h1>
    <p className="text-white/90 max-w-3xl">Your local career coach for resumes, internships, jobs, projects, interview preparation and career growth. Advice uses the same reviewed account evidence as Career Copilot, not an external AI model.</p>
    <div className="flex flex-wrap gap-3 mt-5">{["📄 Resume Advice","🎤 Interview Prep","💼 Job Guidance","🚀 Career Planning"].map(item=><span key={item} className="bg-white/20 px-4 py-2 rounded-xl">{item}</span>)}</div>
    <p className="text-sm text-white/90 mt-4">Local rule-based guidance • No external AI • No hiring predictions • Each question is independent.</p>
  </section>
  <div className="grid md:grid-cols-3 gap-4 mb-8">{mentorSuggestions.map(item=><button key={item} type="button" disabled={loading} onClick={()=>setPrompt(item)} className="bg-white rounded-2xl border border-[#E8E6EF] p-5 text-left hover:border-[#7367F0] hover:shadow-md transition disabled:opacity-50">{item}</button>)}</div>
  <div className="bg-white rounded-3xl border border-[#E8E6EF] shadow-sm">
    <header className="px-5 py-4 border-b border-[#E8E6EF] flex items-center flex-wrap justify-between gap-3"><h2 className="text-xl font-bold">Career Conversation</h2><div className="flex flex-wrap gap-2"><button type="button" className="rounded-xl border border-[#E8E6EF] text-[#7367F0] px-3 py-2 text-xs font-semibold" onClick={()=>navigate("/interview-prep")}>Interview Prep →</button><button type="button" className="rounded-xl border border-[#E8E6EF] text-[#7367F0] px-3 py-2 text-xs font-semibold" onClick={()=>navigate("/copilot")}>Career Copilot →</button><button type="button" disabled={loading||(!messages.length&&!prompt)} className="rounded-xl border border-[#E8E6EF] text-[#7367F0] px-3 py-2 text-xs font-semibold disabled:opacity-50" onClick={()=>{setMessages([]);setPrompt("");}}>Clear conversation</button></div></header>
    <div className="p-4 md:p-6 min-h-[22rem] max-h-[36rem] overflow-y-auto" aria-live="polite">
      {messages.length===0&&<div className="flex flex-col items-center justify-center text-center py-14 text-slate-600"><div className="text-6xl mb-4">🤖</div><h2 className="text-2xl font-bold mb-3">Start a Career Conversation</h2><p className="max-w-md text-sm">Choose a suggestion or ask about your current role, skills, resume, roadmap, projects, applications or interview practice. General factual or company-research questions are outside this local mentor's scope.</p><div className="mt-5 text-sm space-y-2">{["How can I improve my resume checklist?","What projects should I build for my current role?","What is my roadmap?"].map(x=><button key={x} className="block text-[#7367F0] underline mx-auto" onClick={()=>setPrompt(x)}>{x}</button>)}</div></div>}
      {messages.map((message,index)=><div key={index} className={"mb-4 flex "+(message.sender==="user"?"justify-end":"justify-start")}><article className={"max-w-[92%] md:max-w-[75%] p-4 rounded-2xl break-words "+(message.sender==="user"?"bg-[#7367F0] text-white":message.sender==="error"?"bg-red-50 text-red-800 border-red-100 border":"bg-[#F5F3F8] border border-[#E8E6EF]")}><p className="font-semibold mb-2 text-sm">{message.sender==="user"?"You":message.sender==="error"?"Request not completed":"Career Mentor · Local guidance"}</p><p className="whitespace-pre-line leading-7 text-[15px]">{message.text}</p>{message.exercise&&<p className="mt-4 whitespace-pre-line bg-white rounded-xl p-4 text-sm text-slate-700">{message.exercise}</p>}{message.evidence?.length>0&&<p className="mt-3 text-xs text-slate-600">Current evidence: {message.evidence.join(" · ")}</p>}{message.links?.length>0&&<div className="flex flex-wrap gap-2 mt-3">{message.links.map((link,i)=><button key={i} className="border border-[#E8E6EF] rounded-xl bg-white text-[#7367F0] text-sm px-3 py-2 font-semibold" onClick={()=>navigate(link.path)}>{link.label} →</button>)}</div>}{message.supported===false&&<p className="mt-3 text-xs text-slate-500">Topic not covered. Try a suggested question.</p>}</article></div>)}
      {loading&&<div role="status" className="bg-slate-100 rounded-xl p-3 inline-block text-sm">Reviewing current local evidence…</div>}<div ref={bottom}/>
    </div>
  </div>
  <form onSubmit={sendMessage} className="mt-6 bg-white rounded-2xl border border-[#E8E6EF] p-4">
    <label htmlFor="mentor-prompt" className="text-sm font-semibold">Your question</label><div className="flex gap-3 mt-2"><input id="mentor-prompt" type="text" value={prompt} maxLength={500} disabled={loading} onChange={e=>setPrompt(e.target.value)} placeholder="Ask CareerOS Mentor…" className="min-w-0 flex-1 border border-[#E8E6EF] rounded-lg px-4 py-3"/><button type="submit" disabled={loading||!prompt.trim()} className="bg-[#7367F0] hover:opacity-90 text-white px-6 py-3 rounded-lg disabled:opacity-50">{loading?"Reviewing…":"Send"}</button></div>
    <p className="text-xs text-slate-500 mt-2">{prompt.length}/500 • Enter sends • Avoid credentials or sensitive details. Conversation is temporary in this tab and is not sent as history.</p>
  </form>
 </div></div></main></>;
}
export default AICareerMentor;
