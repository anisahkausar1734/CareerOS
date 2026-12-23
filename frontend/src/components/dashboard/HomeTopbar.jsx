import {useEffect,useRef,useState,useSyncExternalStore} from "react";
import {Link,useNavigate} from "react-router-dom";
import {ChevronDown,Search,SquarePen,User,LogOut,Settings} from "lucide-react";
import {getAccount,subscribeAccount,logout} from "../../services/session.js";
import {displayIdentity} from "../../utils/headerIdentity.js";
import {getProfileDisplayName,subscribeProfileDisplayName,loadProfileDisplayName} from "../../services/profileDisplayName.js";
import {searchFeatures,isFeaturePath} from "../../utils/featureSearch.js";
import "../../pages/DashboardHome.css";
import ThemeToggle from "../ThemeToggle.jsx";
export default function HomeTopbar(){
 const [query,setQuery]=useState(""),[open,setOpen]=useState(false),[error,setError]=useState(""),[busy,setBusy]=useState(false);
 const nav=useNavigate(),search=useRef(null),input=useRef(null),results=useRef(null),account=useRef(null);
 const currentAccount=useSyncExternalStore(subscribeAccount,getAccount,getAccount);
 const profileName=useSyncExternalStore(subscribeProfileDisplayName,getProfileDisplayName,getProfileDisplayName);
 const {name,initial}=displayIdentity(currentAccount,profileName),matches=searchFeatures(query),show=open&&!!query.trim();
 useEffect(()=>{if(currentAccount)loadProfileDisplayName(currentAccount)},[currentAccount]);
 useEffect(()=>{function outside(e){if(!search.current?.contains(e.target))setOpen(false);if(!account.current?.contains(e.target)&&account.current?.open)account.current.open=false;}document.addEventListener("pointerdown",outside);return()=>document.removeEventListener("pointerdown",outside)},[]);
 function go(path){if(!isFeaturePath(path))return;setQuery("");setOpen(false);nav(path)}
 function handleSubmit(e){e.preventDefault();if(matches.length)go(matches[0].path)}
 async function handleLogout(){if(busy)return;setBusy(true);setError("");try{await logout();nav("/")}catch{setError("Logout did not complete. Please retry.");setBusy(false)}}
 function keyboard(e){if(e.key==="Escape"){input.current?.focus({preventScroll:true});setOpen(false)}else if(e.key==="ArrowDown"&&show&&matches.length&&e.target===input.current){e.preventDefault();results.current?.querySelector("a")?.focus({preventScroll:true})}}
 return <header className="home-topbar career-shared-topbar">
 <div className="home-brand-mobile"><span><User size={15}/></span> CareerOS</div>
 <form ref={search} className="home-search" onSubmit={handleSubmit} role="search" onKeyDown={keyboard} onBlur={e=>{if(!e.currentTarget.contains(e.relatedTarget))setOpen(false)}}><Search size={17}/>
 <input ref={input} type="search" maxLength={100} aria-label="Search CareerOS features" aria-controls="career-feature-search-results" value={query} onChange={e=>{setQuery(e.target.value);setOpen(true)}} onFocus={()=>setOpen(true)} placeholder="Search CareerOS…"/>
 <button type="submit" aria-label="Search features" disabled={!matches.length}><Search size={15}/></button>
 <div id="career-feature-search-results" className="home-search-results" ref={results} hidden={!show}>{show&&(matches.length?matches.map(({label,path})=><Link key={path} to={path} onClick={()=>{setQuery("");setOpen(false)}}>{label}</Link>):<p role="status">No matching features found.</p>)}</div>
 </form>
 <div className="home-account"><ThemeToggle/><details ref={account} onKeyDown={e=>{if(e.key==="Escape"){account.current.open=false;account.current.querySelector("summary")?.focus({preventScroll:true})}}}><summary aria-label={"Account menu for "+name}><span className="home-avatar" aria-hidden="true">{initial}</span><span className="home-account-name"><b>{name}</b><small>Student</small></span><ChevronDown size={14}/></summary><div className="home-account-menu"><Link to="/profile"><User size={16}/> My Profile</Link><Link to="/profile/edit"><SquarePen size={16}/> Edit profile</Link><Link to="/account-security"><Settings size={16}/> Account Security</Link><button type="button" onClick={handleLogout} disabled={busy}><LogOut size={16}/> {busy?"Signing out…":"Log out"}</button>{error&&<p role="alert">{error}</p>}</div></details><Link className="home-secondary home-edit" to="/profile/edit"><SquarePen size={15}/> Edit profile</Link></div>
 </header>
}
