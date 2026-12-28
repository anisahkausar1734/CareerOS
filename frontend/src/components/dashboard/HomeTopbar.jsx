import CareerOSBrand from "../CareerOSBrand.jsx";
import {journeyTextError} from "../../utils/journeyInputs.js";
import {useEffect,useRef,useState,useSyncExternalStore} from "react";
import {Link,useNavigate} from "react-router-dom";
import {ChevronDown,Search,SquarePen,User,LogOut,Settings,PanelLeftOpen,ArrowLeft} from "lucide-react";
import {getAccount,subscribeAccount,logout} from "../../services/session.js";
import {displayIdentity} from "../../utils/headerIdentity.js";
import {getProfileDisplayName,subscribeProfileDisplayName,loadProfileDisplayName} from "../../services/profileDisplayName.js";
import {searchFeatures,isFeaturePath} from "../../utils/featureSearch.js";
import "../../pages/DashboardHome.css";
import ThemeToggle from "../ThemeToggle.jsx";
import NotificationBell from "../notifications/NotificationBell.jsx";
export default function HomeTopbar({toggleRef,sidebarExpanded,onToggleSidebar,onBack}){
 const [query,setQuery]=useState(""),[open,setOpen]=useState(false),[error,setError]=useState(""),[busy,setBusy]=useState(false);
 const nav=useNavigate(),search=useRef(null),input=useRef(null),results=useRef(null),account=useRef(null);
 const currentAccount=useSyncExternalStore(subscribeAccount,getAccount,getAccount);
 const profileName=useSyncExternalStore(subscribeProfileDisplayName,getProfileDisplayName,getProfileDisplayName);
 const {name,initial}=displayIdentity(currentAccount,profileName),matches=searchFeatures(query),queryIssue=journeyTextError(query,{label:"Search",max:100}),show=open&&(!!query.trim()||!!queryIssue);
 useEffect(()=>{if(currentAccount)loadProfileDisplayName(currentAccount)},[currentAccount]);
 useEffect(()=>{function outside(e){if(!search.current?.contains(e.target))setOpen(false);if(!account.current?.contains(e.target)&&account.current?.open)account.current.open=false;}document.addEventListener("pointerdown",outside);return()=>document.removeEventListener("pointerdown",outside)},[]);
 function go(path){if(!isFeaturePath(path))return;setQuery("");setOpen(false);nav(path)}
 function handleSubmit(e){e.preventDefault();if(matches.length)go(matches[0].path)}
 async function handleLogout(){if(busy)return;setBusy(true);setError("");try{await logout();nav("/")}catch{setError("Logout did not complete. Please retry.");setBusy(false)}}
 function keyboard(e){if(e.key==="Escape"){input.current?.focus({preventScroll:true});setOpen(false)}else if(e.key==="ArrowDown"&&show&&matches.length&&e.target===input.current){e.preventDefault();results.current?.querySelector("a")?.focus({preventScroll:true})}}
 return <header className="home-topbar career-shared-topbar">
 <div className="workspace-navigation-controls">{!sidebarExpanded&&<CareerOSBrand className="careeros-collapsed-brand" symbolOnly/>}{!sidebarExpanded&&<button type="button" className="workspace-nav-button" ref={toggleRef} aria-expanded={!!sidebarExpanded} aria-controls="workspace-sidebar" aria-label={sidebarExpanded?"Collapse sidebar":"Expand sidebar"} title={sidebarExpanded?"Collapse sidebar":"Expand sidebar"} onClick={onToggleSidebar}><PanelLeftOpen size={20}/></button>}<button type="button" className="workspace-nav-button workspace-back-button" onClick={onBack} aria-label="Back" title="Back"><ArrowLeft size={19}/></button></div>
 <form ref={search} className="home-search" onSubmit={handleSubmit} role="search" onKeyDown={keyboard} onBlur={e=>{if(!e.currentTarget.contains(e.relatedTarget))setOpen(false)}}><button type="submit" aria-label="Search features" disabled={!matches.length}><Search size={17} aria-hidden="true"/></button>
 <input ref={input} type="search" maxLength={100} aria-invalid={queryIssue?true:undefined} aria-label="Search CareerOS features" aria-controls="career-feature-search-results" value={query} onChange={e=>{setQuery(e.target.value);setOpen(true)}} onFocus={()=>setOpen(true)} placeholder="Search CareerOS…"/>
 <div id="career-feature-search-results" className="home-search-results" ref={results} hidden={!show}>{show&&(queryIssue?<p role="alert">{queryIssue}</p>:matches.length?matches.map(({label,path})=><Link key={path} to={path} onClick={()=>{setQuery("");setOpen(false)}}>{label}</Link>):<p role="status">No matching features found.</p>)}</div>
 </form>
 <div className="home-account"><ThemeToggle/><NotificationBell/><details ref={account} onKeyDown={e=>{if(e.key==="Escape"){account.current.open=false;account.current.querySelector("summary")?.focus({preventScroll:true})}}}><summary aria-label={"Account menu for "+name}><span className="home-avatar" aria-hidden="true">{initial}</span><span className="home-account-name"><b>{name}</b><small>Student</small></span><ChevronDown size={14}/></summary><div className="home-account-menu"><Link to="/profile"><User size={16}/> My Profile</Link><Link to="/profile/edit"><SquarePen size={16}/> Edit profile</Link><Link to="/settings"><Settings size={16}/> Settings</Link><button type="button" onClick={handleLogout} disabled={busy}><LogOut size={16}/> {busy?"Signing out…":"Log out"}</button>{error&&<p role="alert">{error}</p>}</div></details><Link className="home-secondary home-edit" to="/profile/edit"><SquarePen size={15}/> Edit profile</Link></div>
 </header>
}
