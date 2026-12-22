import { useState, useRef } from "react";
import { useNavigate } from "react-router-dom";
import axios from "axios";
import Sidebar from "../components/Sidebar";
import Topbar from "../components/Topbar";
import { API_ORIGIN } from "../config/apiOrigin.js";
import { copilotSuggestions, safeCopilotLink, copilotError } from "../utils/copilot.js";

function CopilotPage(){
  const navigate=useNavigate();
  const [question,setQuestion]=useState(""),[messages,setMessages]=useState([]),[loading,setLoading]=useState(false);
  const pending=useRef(false);
  async function askCopilot(e){
    e?.preventDefault();const currentQuestion=question.trim();
    if(!currentQuestion||currentQuestion.length>500||pending.current)return;
    pending.current=true;setLoading(true);setQuestion("");
    // Conversation history is transient UI state only; no history, account ID or email is sent.
    setMessages(prev=>[...prev.slice(-38),{sender:"user",text:currentQuestion}]);
    try{
      const {data}=await axios.post(`${API_ORIGIN}/api/copilot/me`,{question:currentQuestion});
      if(typeof data?.response!=="string")throw new Error("Invalid local response");
      setMessages(prev=>[...prev,{sender:"copilot",text:data.response,evidence:Array.isArray(data.evidence)?data.evidence:[],links:Array.isArray(data.links)?data.links:[],supported:data.supported}]);
    }catch(err){setMessages(prev=>[...prev,{sender:"error",text:copilotError(err)}]);}
    finally{setLoading(false);pending.current=false;}
  }
  return <><Sidebar/><main className="md:ml-72 min-h-screen bg-[#F5F3F8]"><Topbar/><div className="p-4 md:p-8"><div className="max-w-6xl mx-auto">
    <section className="bg-gradient-to-r from-[#7367F0] to-[#9D8DFF] text-white rounded-3xl p-8 mb-8">
      <p className="uppercase tracking-wider text-sm text-white/80 mb-2">Career Intelligence</p>
      <h1 className="text-3xl md:text-4xl font-bold mb-3">🤖 CareerOS Copilot</h1>
      <p className="text-white/90 max-w-3xl">Your local career strategist. Get practical rule-based guidance from your current profile, skill gap, roadmap, resume checklist, projects and tracked applications.</p>
      <div className="flex flex-wrap gap-3 mt-5">{["🎯 Profile Analysis","🚀 Career Planning","💼 Job Strategy","📄 Resume Intelligence"].map(t=><span className="bg-white/20 px-4 py-2 rounded-xl" key={t}>{t}</span>)}</div>
      <p className="mt-5 text-sm text-white/90">Local guidance, not generative AI. No external calls, recruiter predictions or automatic applications. Each question is assessed independently; chat history stays in this tab until you leave or clear it.</p>
    </section>
    <div className="grid md:grid-cols-3 gap-4 mb-8">{copilotSuggestions.map(item=><button type="button" disabled={loading} key={item} onClick={()=>setQuestion(item)} className="bg-white rounded-2xl border border-[#E8E6EF] p-5 text-left hover:border-[#7367F0] hover:shadow-md transition disabled:opacity-50">{item}</button>)}</div>
    <form onSubmit={askCopilot} className="bg-white rounded-3xl border border-[#E8E6EF] p-6 mb-8">
      <label htmlFor="copilot-question" className="block text-sm font-semibold mb-2">Ask a career question</label>
      <textarea id="copilot-question" rows={5} maxLength={500} value={question} disabled={loading} onChange={e=>setQuestion(e.target.value)} placeholder="Ask CareerOS Copilot…" className="w-full border border-[#E8E6EF] rounded-xl p-4 resize-none focus:outline-none focus:border-[#7367F0]"/>
      <div className="flex flex-wrap justify-between items-center gap-3 mt-4"><button type="submit" disabled={loading||!question.trim()} className="bg-[#7367F0] text-white px-6 py-3 rounded-xl hover:opacity-90 disabled:opacity-50">{loading?"Reviewing…":"Ask Copilot"}</button><p className="text-xs text-slate-500">{question.length}/500 • Avoid entering credentials or sensitive details.</p></div>
    </form>
    <section className="bg-white rounded-3xl border border-[#E8E6EF] p-6">
      <div className="flex flex-wrap items-center justify-between gap-3 mb-6"><h2 className="text-2xl font-semibold">Conversation</h2><button type="button" disabled={!messages.length||loading} className="rounded-xl border px-4 py-2 text-sm text-[#7367F0] disabled:opacity-50" onClick={()=>{setMessages([]);setQuestion("");}}>Clear conversation</button></div>
      <div className="space-y-4" aria-live="polite">
        {messages.length===0&&<div className="text-center py-16 text-gray-500"><div className="text-6xl mb-4">🤖</div><h3 className="text-xl font-semibold mb-2">Start a Conversation</h3><p>Choose a suggested question or ask about resume evidence, skills, roadmap, projects or application tracking. Repeat the topic explicitly for follow-ups.</p></div>}
        {messages.map((msg,index)=><article key={index} className={msg.sender==="user"?"bg-[#7367F0] text-white p-5 rounded-2xl":msg.sender==="error"?"bg-red-50 text-red-800 border border-red-100 p-5 rounded-2xl":"bg-[#F5F3F8] border border-[#E8E6EF] p-5 rounded-2xl"}>
          <p className="font-semibold mb-2">{msg.sender==="user"?"👤 You":msg.sender==="error"?"Request not completed":"🤖 CareerOS Copilot · Local guidance"}</p>
          <p className="whitespace-pre-line break-words">{msg.text}</p>
          {msg.evidence?.length>0&&<p className="mt-3 text-xs text-slate-600">Current evidence: {msg.evidence.join(" · ")}</p>}
          {msg.links?.length>0&&<div className="flex flex-wrap gap-2 mt-4">{msg.links.filter(safeCopilotLink).map((l,i)=><button key={i} onClick={()=>navigate(l.path)} className="px-3 py-2 rounded-xl bg-white border border-[#E8E6EF] text-sm text-[#7367F0] font-semibold">{l.label} →</button>)}</div>}
          {msg.supported===false&&<p className="text-xs text-slate-500 mt-3">Topic not covered by the local guide.</p>}
        </article>)}
        {loading&&<p className="bg-[#F5F3F8] border border-[#E8E6EF] p-5 rounded-2xl" role="status">🤖 Reviewing the relevant local account evidence…</p>}
      </div>
    </section>
  </div></div></main></>;
}
export default CopilotPage;
