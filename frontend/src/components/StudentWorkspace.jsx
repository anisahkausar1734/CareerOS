import {useEffect,useLayoutEffect,useRef,useState} from "react";
import {useLocation,useNavigationType,useNavigate} from "react-router-dom";
import {X} from "lucide-react";
import Sidebar from "./Sidebar";
import HomeTopbar from "./dashboard/HomeTopbar";
import {subscribeAccount,getAccount} from "../services/session.js";
import {rememberWorkspaceScroll,workspaceScrollAction,resetWorkspaceScroll} from "../utils/workspaceScroll.js";
import {recordWorkspaceEntry,canGoWorkspaceBack,desktopSidebarExpanded,rememberDesktopSidebar,resetWorkspaceHistory} from "../utils/workspaceHistory.js";
import "../styles/studentWorkspace.css";
subscribeAccount(()=>{resetWorkspaceScroll();resetWorkspaceHistory();});
const mobileQuery="(max-width: 1023px)";
const focusables='a[href],button:not([disabled]),input:not([disabled]),select:not([disabled]),textarea:not([disabled]),[tabindex]:not([tabindex="-1"])';
export default function StudentWorkspace({children}){
 const location=useLocation(),navigation=useNavigationType(),navigate=useNavigate();
 const [mobile,setMobile]=useState(()=>window.matchMedia(mobileQuery).matches),[desktopOpen,setDesktopOpen]=useState(desktopSidebarExpanded),[drawer,setDrawer]=useState({key:location.key,open:false});
 const mobileOpen=drawer.key===location.key&&drawer.open;
 if(drawer.key!==location.key)setDrawer({key:location.key,open:false});
 const contentRef=useRef(null),mainRef=useRef(null),drawerRef=useRef(null),toggleRef=useRef(null),closeRef=useRef(null);
 const expanded=mobile?mobileOpen:desktopOpen,drawerOpen=mobile&&mobileOpen;
 useEffect(()=>{
  const media=window.matchMedia(mobileQuery);
  const update=()=>{setMobile(media.matches);setDrawer(previous=>({...previous,open:false}));};
  media.addEventListener("change",update);return()=>media.removeEventListener("change",update);
 },[]);
 function closeDrawer(restore=true){setDrawer({key:location.key,open:false});requestAnimationFrame(()=>{if(restore)toggleRef.current?.focus({preventScroll:true});else mainRef.current?.focus({preventScroll:true});});}
 function toggleSidebar(){if(mobile){setDrawer({key:location.key,open:!mobileOpen});}else {const next=!desktopOpen;setDesktopOpen(next);rememberDesktopSidebar(next);requestAnimationFrame(()=>{if(next)drawerRef.current?.querySelector("[data-sidebar-collapse]")?.focus({preventScroll:true});else toggleRef.current?.focus({preventScroll:true});});}}
 useLayoutEffect(()=>{if(drawerOpen)closeRef.current?.focus({preventScroll:true});},[drawerOpen]);
 function drawerKeys(event){
  if(event.key==="Escape"){event.preventDefault();closeDrawer();return;}
  if(event.key!=="Tab")return;
  const controls=Array.from(drawerRef.current?.querySelectorAll(focusables)||[]).filter(element=>element.getClientRects().length);
  const first=controls[0],last=controls.at(-1);
  if(event.shiftKey&&document.activeElement===first){event.preventDefault();last?.focus();}
  else if(!event.shiftKey&&document.activeElement===last){event.preventDefault();first?.focus();}
 }
 function back(){
  if(canGoWorkspaceBack(window.history.state?.idx,location.key)){navigate(-1);return;}
  if(location.pathname!=="/dashboard"||location.search||location.hash)navigate("/dashboard",{replace:true});
  else contentRef.current?.scrollTo({top:0,left:0,behavior:"instant"});
 }
 useLayoutEffect(()=>{
   const content=contentRef.current,main=mainRef.current;
   if(!content||!main)return;
   const original=window.history.scrollRestoration;
   window.history.scrollRestoration="manual";
   recordWorkspaceEntry({index:window.history.state?.idx,key:location.key,navigation});
   const action=workspaceScrollAction({key:location.key,pathname:location.pathname,hash:location.hash,navigation});
   let frame=0,observer=null,restoreTimer=0;
   const cancelDeferred=()=>{observer?.disconnect();observer=null;window.clearTimeout(restoreTimer);};
   if(action.kind==="position"){
     content.scrollTo({top:action.y,left:0,behavior:"instant"});
     // Retry briefly on asynchronous page rendering, cancel immediately when the user interacts.
     if(navigation==="POP"&&action.y>content.scrollTop+2&&typeof ResizeObserver!=="undefined"){
       observer=new ResizeObserver(()=>{content.scrollTo({top:action.y,left:0,behavior:"instant"});if(content.scrollTop+2>=action.y)cancelDeferred();});observer.observe(main);restoreTimer=window.setTimeout(cancelDeferred,1500);
     }
   }else if(action.kind==="anchor"){
     const anchor=()=>{let id;try{id=decodeURIComponent(action.hash.slice(1));}catch{return;}const element=document.getElementById(id);if(element&&content.contains(element))element.scrollIntoView({block:"start",behavior:"instant"});};
     anchor();frame=window.requestAnimationFrame(anchor);
   }
   const save=()=>{if(getAccount())rememberWorkspaceScroll(location.key,content.scrollTop);};
   content.addEventListener("scroll",save,{passive:true});
   for(const name of ["wheel","touchstart","pointerdown","keydown"])content.addEventListener(name,cancelDeferred,{passive:true});
   return()=>{window.cancelAnimationFrame(frame);cancelDeferred();content.removeEventListener("scroll",save);for(const name of ["wheel","touchstart","pointerdown","keydown"])content.removeEventListener(name,cancelDeferred);window.history.scrollRestoration=original;};
 },[location.key,location.pathname,location.hash,navigation]);
 return <div className="student-workspace" data-sidebar-expanded={expanded} data-mobile={mobile}>
   {drawerOpen&&<button type="button" className="workspace-sidebar-backdrop" aria-label="Close navigation menu" tabIndex={-1} onClick={()=>closeDrawer()}/>}
   <div id="workspace-sidebar" className="workspace-sidebar-shell" ref={drawerRef} hidden={!expanded} role={drawerOpen?"dialog":undefined} aria-modal={drawerOpen?true:undefined} aria-label={drawerOpen?"CareerOS menu":undefined} onKeyDown={drawerKeys} onClick={e=>{if(drawerOpen&&e.target.closest(".career-sidebar a,.career-sidebar button")&&!e.ctrlKey&&!e.metaKey&&!e.shiftKey&&!e.altKey)closeDrawer(false);}}>
    {mobile&&<div className="workspace-drawer-header"><strong>Navigation</strong><button ref={closeRef} type="button" aria-label="Close sidebar" className="workspace-nav-button" onClick={()=>closeDrawer()}><X size={19}/></button></div>}
    <Sidebar visible={expanded} onCollapse={mobile?undefined:toggleSidebar}/>
   </div>
   <div className="student-workspace-column" inert={drawerOpen||undefined}>
    <a className="workspace-skip" href="#student-workspace-main" onClick={e=>{e.preventDefault();mainRef.current?.focus();}}>Skip to page content</a>
    <HomeTopbar key={location.key} toggleRef={toggleRef} sidebarExpanded={expanded} onToggleSidebar={toggleSidebar} onBack={back}/>
    <div ref={contentRef} className="student-workspace-content" id="student-workspace-content"><div ref={mainRef} id="student-workspace-main" tabIndex={-1}>{children}</div></div>
   </div>
 </div>;
}
