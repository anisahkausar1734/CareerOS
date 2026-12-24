import {useEffect,useState} from "react";
import axios from "axios";
import {API_ORIGIN} from "../config/apiOrigin.js";
// Reuse the dashboard's account-scoped evidence requests in Copilot.
export function usePlanEvidence(email,enabled=true){
 const [record,setRecord]=useState({key:null,data:{}}),[attempt,setAttempt]=useState(0);
 const key=JSON.stringify([email,attempt]);
 const state=enabled&&record.key===key?record.data:{};
 useEffect(()=>{
   if(!email||!enabled)return;
   const controller=new AbortController();
   const routes={profile:"/api/student-profile/"+encodeURIComponent(email),skillGap:"/api/career/skill-gap/me",roadmap:"/api/roadmap/me",projects:"/api/portfolio/me",resume:"/api/resume-analysis/me",applications:"/api/applications/me"};
   const update=(name,value)=>{if(!controller.signal.aborted)setRecord(previous=>({key,data:{...(previous.key===key?previous.data:{}),[name]:value}}))};
   for(const [name,path] of Object.entries(routes))axios.get(API_ORIGIN+path,{signal:controller.signal,timeout:8000}).then(({data})=>update(name,{data})).catch(error=>update(name,{error:error.response?.status||"network"}));
   return()=>controller.abort();
 },[email,key,enabled]);
 return {state,refresh:()=>setAttempt(a=>a+1),pending:Object.keys(state).length<6,evidence:Object.fromEntries(Object.entries(state).map(([k,v])=>[k,v.data]))};
}
