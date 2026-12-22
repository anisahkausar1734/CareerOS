import { useEffect, useState } from "react";
import AppRoutes from "./routes/AppRoutes";
import { bootstrapSession } from "./services/session.js";
import { IS_HOSTED_BUILD } from "./config/apiOrigin.js";
function App() {
  const [status,setStatus]=useState('loading');
  useEffect(()=>{let active=true;bootstrapSession().then(()=>{if(active)setStatus('ready')}).catch(()=>{if(active)setStatus('error')});return()=>{active=false}},[]);
  if(status==='loading')return <p className="p-8">Checking your secure CareerOS session…</p>;
  if(status==='error')return <div className="p-8"><h1 className="text-xl font-semibold">CareerOS server is unavailable</h1><p>Your session could not be verified. No information was loaded.</p><button className="mt-4 bg-indigo-600 text-white px-4 py-2 rounded" onClick={()=>window.location.reload()}>Try again</button></div>;
  return <>{IS_HOSTED_BUILD && <aside role="note" className="bg-amber-50 border-b border-amber-200 px-4 py-2 text-center text-xs font-medium text-amber-900">Private synthetic-data pilot only. Do not enter real names, student IDs, emails, résumés or other personal data. Registration and password recovery are disabled here.</aside>}<AppRoutes /></>;
}
export default App;
