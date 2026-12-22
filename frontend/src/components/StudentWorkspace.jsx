import {useLayoutEffect} from "react";
import {useLocation,useNavigationType} from "react-router-dom";
import Sidebar from "./Sidebar";
import HomeTopbar from "./dashboard/HomeTopbar";
import {subscribeAccount,getAccount} from "../services/session.js";
import {rememberWorkspaceScroll,workspaceScrollAction,resetWorkspaceScroll} from "../utils/workspaceScroll.js";
import "../styles/studentWorkspace.css";
subscribeAccount(resetWorkspaceScroll);
export default function StudentWorkspace({children}){
 const location=useLocation(),navigation=useNavigationType();
 useLayoutEffect(()=>{
   const original=window.history.scrollRestoration;
   window.history.scrollRestoration="manual";
   const action=workspaceScrollAction({key:location.key,pathname:location.pathname,hash:location.hash,navigation});
   let frame=0,observer=null,restoreTimer=0;
   const cancelDeferred=()=>{observer?.disconnect();observer=null;window.clearTimeout(restoreTimer)};
   if(action.kind==="position"){
     window.scrollTo({top:action.y,left:0,behavior:"instant"});
     // A data-loaded page may initially be shorter than its previous position. Retry briefly
     // only on Back/Forward and stop as soon as the user interacts.
     if(navigation==="POP"&&action.y>window.scrollY+2&&typeof ResizeObserver!=="undefined"){
       const content=document.getElementById("student-workspace-main");
       if(content){observer=new ResizeObserver(()=>{window.scrollTo({top:action.y,left:0,behavior:"instant"});if(window.scrollY+2>=action.y)cancelDeferred()});observer.observe(content);restoreTimer=window.setTimeout(cancelDeferred,1500)}
     }
   }
   else if(action.kind==="anchor"){
     // A valid explicit in-page target wins; delayed data-driven feature focus stays with its page.
     const anchor=()=>{let id;try{id=decodeURIComponent(action.hash.slice(1))}catch{return}document.getElementById(id)?.scrollIntoView({block:"start",behavior:"instant"})};
     anchor();frame=window.requestAnimationFrame(anchor);
   }
   const save=()=>{if(getAccount())rememberWorkspaceScroll(location.key,window.scrollY)};
   window.addEventListener("scroll",save,{passive:true});
   for(const name of ["wheel","touchstart","pointerdown","keydown"])window.addEventListener(name,cancelDeferred,{passive:true});
   return()=>{window.cancelAnimationFrame(frame);cancelDeferred();window.removeEventListener("scroll",save);for(const name of ["wheel","touchstart","pointerdown","keydown"])window.removeEventListener(name,cancelDeferred);window.history.scrollRestoration=original};
 },[location.key,location.pathname,location.hash,navigation]);
 return <div className="student-workspace"><a className="workspace-skip" href="#student-workspace-main">Skip to page content</a><Sidebar/><div className="student-workspace-column"><HomeTopbar key={location.key}/><div className="student-workspace-content" id="student-workspace-content"><div id="student-workspace-main" tabIndex={-1}>{children}</div></div></div></div>
}
