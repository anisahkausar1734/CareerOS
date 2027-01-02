import {useConfirmation} from "../confirmation/useConfirmation.js";
import {useCallback,useEffect,useRef,useState} from "react";
import axios from "axios";
import {API_ORIGIN,hostedFeatureUnavailable} from "../../config/apiOrigin.js";
import {getAccount} from "../../services/session.js";
import {explorerSavePayload,validExplorerView,explorerError,MAX_EXPLORER_ENTRIES,toggleRoadmapShortlist} from "../../utils/careerExplorerUi.js";
const endpoint=API_ORIGIN+"/api/career-explorer/saved";
const empty=()=>({revision:0,entries:[],preferences:[]});
export default function useCareerExplorerSaved(account){
 const confirmAction=useConfirmation();
 const [saved,setSaved]=useState(empty),[draft,setDraft]=useState(empty),[loaded,setLoaded]=useState(hostedFeatureUnavailable("explorer-saved")),[busy,setBusy]=useState(!hostedFeatureUnavailable("explorer-saved")),[conflict,setConflict]=useState(false),[error,setError]=useState(""),[notice,setNotice]=useState("");
 const alive=useRef(false),request=useRef(null);
 const current=useCallback(()=>alive.current&&getAccount()===account,[account]);
 const dirty=JSON.stringify([saved.entries,saved.preferences])!==JSON.stringify([draft.entries,draft.preferences]),valid=!!explorerSavePayload(draft,saved.revision);
 const replace=useCallback(view=>{setSaved(view);setDraft(structuredClone(view));setLoaded(true);setConflict(false);},[]);
 const load=useCallback(async()=>{if(hostedFeatureUnavailable("explorer-saved")||!current()||request.current)return;const ctl=new AbortController();request.current=ctl;setBusy(true);setError("");setNotice("");try{const {data}=await axios.get(endpoint,{signal:ctl.signal});if(!current()||ctl.signal.aborted)return;if(!validExplorerView(data))throw Error("Invalid exploration list");replace(data);}catch(e){if(current()&&!ctl.signal.aborted){setLoaded(false);setError(explorerError(e));}}finally{if(request.current===ctl)request.current=null;if(current()&&!ctl.signal.aborted)setBusy(false);}},[current,replace]);
 useEffect(()=>{let mounted=true;alive.current=true;queueMicrotask(()=>{if(mounted&&!hostedFeatureUnavailable("explorer-saved"))load();});return()=>{mounted=false;alive.current=false;request.current?.abort();request.current=null;};},[load]);
 function edit(fn){if(busy)return;setDraft(fn);setNotice("");}
 function add(roleId){if(draft.entries.some(x=>x.roleId===roleId))return;if(draft.entries.length>=MAX_EXPLORER_ENTRIES){setError("You can keep up to 20 careers in the exploration list.");return;}edit(d=>({...d,entries:[...d.entries,{roleId,status:"INTERESTED",activityTried:false,reflection:""}]}));}
 function change(roleId,patch){edit(d=>({...d,entries:d.entries.map(r=>r.roleId===roleId?{...r,...patch}:r)}));}
 function remove(roleId){edit(d=>({...d,entries:d.entries.filter(r=>r.roleId!==roleId)}));}
 function togglePreference(id){edit(d=>({...d,preferences:d.preferences.includes(id)?d.preferences.filter(x=>x!==id):[...d.preferences,id]}));}
 async function persist(next){if(hostedFeatureUnavailable("explorer-saved")||!current()||request.current||!loaded||conflict)return;const payload=explorerSavePayload(next,saved.revision);if(!payload)return;const ctl=new AbortController();request.current=ctl;setBusy(true);setError("");setNotice("");try{const {data}=await axios.put(endpoint,payload,{signal:ctl.signal});if(!current()||ctl.signal.aborted)return;if(!validExplorerView(data))throw Error("Invalid saved list");replace(data);setNotice("Exploration list and preferences saved privately.");}catch(e){if(current()&&!ctl.signal.aborted){if(e?.response?.status===409)setConflict(true);setError(explorerError(e));}}finally{if(request.current===ctl)request.current=null;if(current()&&!ctl.signal.aborted)setBusy(false);}}
 function save(){if(dirty)return persist(draft);}
 function toggleShortlist(roleId){if(!loaded||conflict||busy||dirty)return;const next=toggleRoadmapShortlist(saved,roleId);if(!next){setError("You can keep up to 20 careers in the exploration list.");return;}return persist(next);}
 async function clearSaved(){if(hostedFeatureUnavailable("explorer-saved")||!loaded||conflict||!current()||request.current||!(await confirmAction("Clear your saved career exploration, preferences and reflections? Other CareerOS records will not change.")))return;if(!current()||request.current)return;const ctl=new AbortController();request.current=ctl;setBusy(true);setError("");setNotice("");try{const {data}=await axios.delete(endpoint,{params:{expectedRevision:saved.revision},signal:ctl.signal});if(!current()||ctl.signal.aborted)return;if(!validExplorerView(data)||data.entries.length||data.preferences.length)throw Error("Invalid cleared list");replace(data);setNotice("Saved exploration cleared. Other CareerOS records are unchanged.");}catch(e){if(current()&&!ctl.signal.aborted){if(e?.response?.status===409)setConflict(true);setError(explorerError(e));}}finally{if(request.current===ctl)request.current=null;if(current()&&!ctl.signal.aborted)setBusy(false);}}
 async function reload(){if(!dirty||(await confirmAction("Discard these unsaved exploration edits and reload the saved list?")))load();}
 return {saved,draft,loaded,busy,dirty,valid,conflict,error,notice,add,change,remove,togglePreference,toggleShortlist,save,clearSaved,reload,sessionOnly:hostedFeatureUnavailable("explorer-saved")||!loaded};
}
