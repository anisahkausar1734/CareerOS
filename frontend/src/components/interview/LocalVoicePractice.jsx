import {useCallback,useEffect,useRef,useState} from "react";
import {Mic,Square,Trash2} from "lucide-react";
import {getAccount,subscribeAccount} from "../../services/session.js";
const MAX_MS=120000,MAX_BYTES=8*1024*1024;
// Browser-only audio. A recording is never sent to CareerOS or a speech service.
export default function LocalVoicePractice(){
 const [phase,setPhase]=useState("idle"),[url,setUrl]=useState(""),[seconds,setSeconds]=useState(0),[message,setMessage]=useState("");
 const resources=useRef({generation:0,recorder:null,stream:null,timer:null,tick:null,url:null,started:0});
 function clearTimers(r){clearTimeout(r.timer);clearInterval(r.tick);r.timer=r.tick=null;}
 const cleanup=useCallback(()=>{
  const r=resources.current;r.generation++;clearTimers(r);
  if(r.recorder&&r.recorder.state!=="inactive")try{r.recorder.stop();}catch{/* already stopped */}
  r.recorder=null;r.stream?.getTracks().forEach(track=>track.stop());r.stream=null;
  if(r.url)URL.revokeObjectURL(r.url);r.url=null;
 },[]);
 const reset=useCallback(()=>{cleanup();setPhase("idle");setUrl("");setSeconds(0);setMessage("");},[cleanup]);
 useEffect(()=>{const unsubscribe=subscribeAccount(reset);return()=>{unsubscribe();cleanup();};},[cleanup,reset]);
 const supported=typeof window!=="undefined"&&typeof window.MediaRecorder==="function"&&Boolean(navigator.mediaDevices?.getUserMedia);
 async function start(){
  if(!supported||phase==="requesting"||phase==="recording")return;
  reset();const r=resources.current,gen=r.generation,owner=getAccount();if(!owner)return;
  const valid=()=>r.generation===gen&&getAccount()===owner;
  setPhase("requesting");
  try{
   const stream=await navigator.mediaDevices.getUserMedia({audio:true,video:false});
   if(!valid()){stream.getTracks().forEach(t=>t.stop());return;}
   r.stream=stream;const recorder=new MediaRecorder(stream);r.recorder=recorder;
   const chunks=[];let total=0,tooLarge=false;const elapsed=()=>Math.min(MAX_MS,Math.max(0,performance.now()-r.started));
   recorder.ondataavailable=e=>{
    if(!valid()||!e.data.size)return;
    total+=e.data.size;if(total>MAX_BYTES){tooLarge=true;chunks.length=0;if(recorder.state!=="inactive")recorder.stop();return;}
    if(!tooLarge)chunks.push(e.data);
   };
   recorder.onerror=()=>{if(valid()){reset();setMessage("Recording could not continue. Nothing was uploaded.");}};
   recorder.onstop=()=>{
    if(!valid())return;
    clearTimers(r);stream.getTracks().forEach(t=>t.stop());r.stream=null;r.recorder=null;
    setSeconds(Math.round(elapsed()/1000));setPhase("idle");
    if(tooLarge||!chunks.length){setMessage(tooLarge?"Recording exceeded the local size limit. Try a shorter answer.":"No playable audio was captured.");return;}
    const blob=new Blob(chunks,{type:recorder.mimeType||chunks[0].type});
    if(blob.size>MAX_BYTES)return;
    r.url=URL.createObjectURL(blob);setUrl(r.url);setPhase("ready");
   };
   r.started=performance.now();recorder.start(250);setPhase("recording");
   r.tick=setInterval(()=>{if(valid())setSeconds(Math.floor(elapsed()/1000));},250);
   r.timer=setTimeout(()=>{if(valid()&&recorder.state!=="inactive")recorder.stop();},MAX_MS);
  }catch{if(valid()){reset();setMessage("Microphone recording unavailable or permission was not granted. Continue with written practice.");}}
 }
 return <details className="career-panel rounded-xl border p-3 space-y-3"><summary className="cursor-pointer font-semibold">Optional voice practice</summary><p className="text-sm">Record up to two minutes, then listen to your own answer. Recordings stay in this page, are not saved, uploaded, transcribed or graded. Use a fictional example if you are practicing in the hosted pilot.</p>{!supported?<p role="status">Audio recording is unavailable in this browser or connection. Practice aloud instead.</p>:<div className="flex flex-wrap gap-2 items-center"><button type="button" className="resume-review-button" disabled={phase==="recording"||phase==="requesting"} onClick={start}><Mic size={16}/>{phase==="requesting"?"Waiting for microphone…":"Record answer"}</button>{phase==="recording"&&<><button type="button" className="resume-review-button" onClick={()=>{const rec=resources.current.recorder;if(rec?.state!=="inactive")rec?.stop();}}><Square size={15}/> Stop</button><span aria-live="off">{seconds}s</span></>}{["requesting","recording","ready"].includes(phase)&&<button type="button" className="resume-review-button" onClick={reset}><Trash2 size={16}/>{phase==="ready"?"Delete recording":"Cancel recording"}</button>}</div>}{url&&<div><p className="text-sm">Recorded duration: {seconds} seconds</p><audio controls src={url} aria-label="Play your recorded answer" className="max-w-full"/></div>}{message&&<p role="status" className="text-sm">{message}</p>}</details>;
}
