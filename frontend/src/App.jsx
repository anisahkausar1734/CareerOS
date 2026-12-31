import { useEffect, useState } from "react";
import AppRoutes from "./routes/AppRoutes";
import BetaWorkspace from "./pages/BetaWorkspace.jsx";
import HostedValidationConsole from "./pages/HostedValidationConsole.jsx";
import { bootstrapSession, setAccount, invalidateCsrf } from "./services/session.js";
import { IS_HOSTED_BUILD,installFullInvite,clearFullInvite } from "./config/apiOrigin.js";
function OrdinaryApp({release}) {
  const [status,setStatus]=useState('loading');
  useEffect(()=>{let active=true;bootstrapSession().then(()=>{if(active)setStatus('ready')}).catch(()=>{if(active)setStatus('error')});return()=>{active=false}},[]);
  if(status==='loading')return <p className="p-8">Checking your secure CareerOS session…</p>;
  if(status==='error')return <div className="p-8"><h1 className="text-xl font-semibold">CareerOS server is unavailable</h1><p>Your session could not be verified. No information was loaded.</p><button className="mt-4 bg-indigo-600 text-white px-4 py-2 rounded" onClick={()=>window.location.reload()}>Try again</button></div>;
  return <>{IS_HOSTED_BUILD && !release && <aside role="note" className="bg-amber-50 border-b border-amber-200 px-4 py-2 text-center text-xs font-medium text-amber-900">Private synthetic-data pilot only. Do not enter real names, student IDs, emails, resumes or other personal data. Registration and password recovery are disabled here.</aside>}{release&&<aside role="note" className="bg-amber-50 border-b border-amber-200 px-4 py-2 text-center text-xs font-medium text-amber-900">Invite-only evaluation · Own records only · No external AI, live search or repository processing. Privacy and withdrawal: Settings.</aside>}<AppRoutes /></>;
}
// Only the dedicated console bypasses the ordinary account bootstrap. Its own
// capabilities and every operation require the server validation credential.
function ReleaseApp(){
  const [ready,setReady]=useState(!IS_HOSTED_BUILD),[release,setRelease]=useState(null),[expired,setExpired]=useState(false),[starting,setStarting]=useState(false);
  useEffect(()=>{
    if(!IS_HOSTED_BUILD)return;
    let active=true;
    fetch("/api/beta/status",{credentials:"same-origin",cache:"no-store",redirect:"error"}).then(r=>r.status===503?{starting:true}:r.ok?r.json():null).catch(()=>({starting:true})).then(value=>{
      if(!active)return;
      if(value?.starting===true){setStarting(true);setReady(true);return;}
      const current=installFullInvite(value);
      if(current&&window.location.pathname==="/beta"){window.location.replace("/");return;}
      setRelease(current);setReady(true);
    });
    return ()=>{active=false;clearFullInvite();};
  },[]);
  useEffect(()=>{
    if(!release)return;
    const timer=window.setTimeout(()=>{clearFullInvite();invalidateCsrf();setAccount(null);setRelease(null);setExpired(true);},Math.max(0,Date.parse(release.expiresAt)-Date.now()));
    return ()=>window.clearTimeout(timer);
  },[release]);
  if(!ready)return <p role="status" className="p-8">Checking invitation release…</p>;
  if(starting)return <main className="p-8"><h1 className="text-xl font-semibold">CareerOS is starting</h1><p>Validation checks are not ready. Your workspace has not been loaded.</p><button onClick={()=>window.location.reload()} className="mt-3 rounded-xl px-4 py-2 bg-indigo-600 text-white">Retry</button></main>;
  if(expired)return <main className="p-8"><h1 className="text-xl font-semibold">Invite-only evaluation ended</h1><p>Your private workspace is no longer open. Contact the operator for account data requests.</p></main>;
  if(window.location.pathname === "/beta"&&!release)return <BetaWorkspace/>;
  return <OrdinaryApp release={release}/>;
}
function App() {
  return window.location.pathname === "/hosted-validation" ? <HostedValidationConsole/> : <ReleaseApp/>;
}
export default App;
