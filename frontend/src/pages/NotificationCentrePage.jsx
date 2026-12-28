import {PageHeader} from "../components/PageLayout.jsx";
import {useEffect,useState,useSyncExternalStore} from "react";
import {useSearchParams} from "react-router-dom";
import {Bell,RefreshCw,Settings} from "lucide-react";
import {NotificationFeed,NotificationPreferences,MarkAll} from "../components/notifications/NotificationUi.jsx";
import {refreshNotifications,useNotificationState} from "../components/notifications/notificationStore.js";
import {subscribeAccount} from "../services/session.js";
import {getOpportunitySessionRevision} from "../utils/opportunityHandoff.js";
import {NOTIFICATION_CATEGORIES} from "../utils/notificationCentre.js";

function NotificationCentreWorkspace(){
 const state=useNotificationState(),[search,setSearch]=useSearchParams();
 const [status,setStatus]=useState("ALL"),[category,setCategory]=useState("ALL"),[keyword,setKeyword]=useState("");
 const preferences=search.get("view")==="preferences";
 useEffect(()=>{refreshNotifications({force:true});},[]);
 return <main className="career-workspace"><div className="career-content career-feature-content notification-centre">
  <PageHeader icon={Bell} title="Notification Centre" description="Stay organized with reminders and milestones from your saved CareerOS records." actions={state.status!=="HOSTED"&&<><button type="button" className="career-page-action secondary" disabled={state.busy||state.status==="LOADING"} onClick={()=>refreshNotifications({force:true})}><RefreshCw size={16}/> Refresh</button><button type="button" className="career-page-action secondary" disabled={!state.view||state.busy} onClick={()=>setSearch(preferences?{}:{view:"preferences"})}><Settings size={16}/> {preferences?"Back to notifications":"Preferences"}</button></>}/>
  <section className="career-panel notification-centre-body"><p className="notification-muted">Your actual recorded deadlines, tasks, completed practice and progress. Current reminders, not live employer updates or background alerts.</p>
   <div className="notification-centre-toolbar"><div><h2>{preferences?"Preferences":"Your notifications"}</h2>{state.view&&<p className="notification-muted">{state.view.unreadCount} unread{state.view.truncated||state.view.unavailableCategories.length?" among shown":""} · checked for {state.view.today} ({state.view.timeZone})</p>}</div></div>
   {preferences&&state.status==="READY"?<NotificationPreferences key={state.view.revision} view={state.view} busy={state.busy} onClose={()=>setSearch({})}/>:<>
   {state.status==="READY"&&<><div className="notification-filters"><div className="notification-tabs" role="group" aria-label="Filter notification status">{[["ALL","All"],["UNREAD","Unread"],["ARCHIVED","Archived"]].map(([id,label])=><button type="button" key={id} aria-pressed={status===id} onClick={()=>setStatus(id)}>{label}</button>)}</div><MarkAll state={state}/><label className="notification-field">Category<select value={category} onChange={e=>setCategory(e.target.value)}><option value="ALL">All categories</option>{Object.entries(NOTIFICATION_CATEGORIES).map(([id,label])=><option key={id} value={id}>{label}</option>)}</select></label><label className="notification-field">Search notifications<input type="search" maxLength={100} value={keyword} onChange={e=>setKeyword(e.target.value)} placeholder="Search current notifications"/></label></div><p className="notification-muted">Read, archive or delete current notices without changing the source record. Reminders refresh from the current saved records; obsolete notices disappear.</p></>}
   <NotificationFeed state={state} status={status} category={category} search={keyword}/></>}
  </section>
 </div></main>;
}

export default function NotificationCentrePage(){const revision=useSyncExternalStore(subscribeAccount,getOpportunitySessionRevision,getOpportunitySessionRevision);return <NotificationCentreWorkspace key={revision}/>;}
