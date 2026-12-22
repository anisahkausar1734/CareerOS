import { useEffect, useState } from "react";
import AppRoutes from "./routes/AppRoutes";
import { bootstrapSession } from "./services/session.js";
function App() {
  const [status,setStatus]=useState('loading');
  useEffect(()=>{let active=true;bootstrapSession().then(()=>{if(active)setStatus('ready')}).catch(()=>{if(active)setStatus('error')});return()=>{active=false}},[]);
  if(status==='loading')return <p className="p-8">Checking your secure CareerOS session…</p>;
  if(status==='error')return <div className="p-8"><h1 className="text-xl font-semibold">CareerOS server is unavailable</h1><p>Your session could not be verified. No information was loaded.</p><button className="mt-4 bg-indigo-600 text-white px-4 py-2 rounded" onClick={()=>window.location.reload()}>Try again</button></div>;
  return <AppRoutes />;
}
export default App;
