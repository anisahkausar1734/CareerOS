import {useConfirmation} from "../confirmation/useConfirmation.js";
import {useState} from "react";
import {Link,useNavigate} from "react-router-dom";
import {Bell,BellRing,CalendarClock,Award,ClipboardList,MessageCircle,TrendingUp,Archive,RotateCcw,Trash2,Check,CheckCheck,RefreshCw,Settings,ArrowRight} from "lucide-react";
import {refreshNotifications,updateNotifications} from "./notificationStore.js";
import {NOTIFICATION_CATEGORIES,NOTIFICATION_LEADS,filterNotifications,notificationWhen,groupNotifications,validNotificationPreferences} from "../../utils/notificationCentre.js";
import "../../styles/notificationCentre.css";

const icons={APPLICATIONS:ClipboardList,GUIDED_PLANS:CalendarClock,CREDENTIALS:Award,INTERVIEW:MessageCircle,PROGRESS:TrendingUp};
const prefs=[["applications","Application deadlines, tasks and recruitment reminders"],["guidedPlans","Saved Copilot plan tasks"],["credentials","Recorded credential expiry dates"],["interview","Completed interview practice"],["progress","Explicitly saved progress snapshots"]];
export function NotificationEmpty({state,filtered=false}){
 if(state.status==="HOSTED")return <p className="notification-note">Private notifications are unavailable in the closed hosted pilot. They work with your own saved records in the local workspace.</p>;
 if(["IDLE","LOADING"].includes(state.status))return <p role="status" className="notification-muted">Loading your notifications…</p>;
 if(state.status==="ERROR")return <div className="notification-note"><p role="alert">{state.error}</p><button type="button" className="notification-button" onClick={()=>refreshNotifications({force:true})}><RefreshCw size={14}/> Retry</button></div>;
 if(filtered)return <p className="notification-muted">No notifications match your filters.</p>;
 return <div className="notification-empty"><BellRing size={25}/><strong>{state.view?.unavailableCategories.length?"No notifications from the available sources.":"You're all caught up."}</strong><p className="notification-muted"> {state.view?.unavailableCategories.length?"Some sources could not be loaded. Refresh to check again.":"No new notifications right now."}</p></div>;
}
export function NotificationSourceNotice({view}){
 if(!view)return null;
 return <>{view.unavailableCategories.length>0&&<p className="notification-note">Couldn't check: {view.unavailableCategories.map(c=>NOTIFICATION_CATEGORIES[c]).join(", ")}. Counts may be incomplete.</p>}{view.truncated&&<p className="notification-note">Showing a bounded selection of current notifications; additional events may exist.</p>}</>;
}
export function NotificationRow({entry,view,disabled,compact=false,onNavigate}){
 const confirmAction=useConfirmation();
 const Icon=icons[entry.category]||Bell,nav=useNavigate();
 function open(){if(disabled)return;if(!entry.read&&!entry.archived)updateNotifications("READ",[entry.id]);onNavigate?.();nav(entry.path);}
 return <article className="notification-row" data-unread={!entry.read&&!entry.archived}>
  <span className={"notification-category-icon notification-category-"+entry.category.toLowerCase()}><Icon size={18}/></span><div className="notification-row-content">
   <div className="notification-row-head"><button type="button" className="notification-title-link" onClick={open} disabled={disabled}>{entry.title}</button>{!entry.read&&!entry.archived&&<span className="notification-dot" aria-label="Unread"/>}</div>
   <p>{entry.message}</p>
   <p className="notification-muted notification-metadata">{NOTIFICATION_CATEGORIES[entry.category]} · {notificationWhen(entry,view.today,view.observedAt)}{entry.dueDate?" · "+entry.dueDate:""}{entry.priority==="HIGH"?" · High priority":""}</p>
   {!compact&&<div className="notification-actions"><button type="button" className="notification-button" disabled={disabled} onClick={open}>Open source <ArrowRight size={14}/></button>{!entry.archived&&<button type="button" className="notification-button" disabled={disabled} onClick={()=>updateNotifications(entry.read?"UNREAD":"READ",[entry.id])}>{entry.read?"Mark unread":"Mark read"}</button>}<button type="button" className="notification-button" disabled={disabled} onClick={()=>updateNotifications(entry.archived?"RESTORE":"ARCHIVE",[entry.id])}>{entry.archived?<><RotateCcw size={14}/> Restore</>:<><Archive size={14}/> Archive</>}</button><button type="button" className="notification-button" disabled={disabled} onClick={async ()=>{if((await confirmAction("Delete this notification? The source record will not be changed.")))updateNotifications("DELETE",[entry.id]);}}><Trash2 size={14}/> Delete</button></div>}
  </div>
 </article>;
}
export function MarkAll({state}){return <button type="button" className="notification-button" disabled={state.busy||state.status!=="READY"||!state.view?.unreadCount} onClick={()=>updateNotifications("READ_ALL",[])}><CheckCheck size={15}/> {state.view?.truncated?"Mark shown as read":"Mark all as read"}</button>}
export function NotificationPreferences({view,busy,onClose}){
 const [draft,setDraft]=useState(()=>({...view.preferences}));
 const changed=JSON.stringify(draft)!==JSON.stringify(view.preferences),valid=validNotificationPreferences(draft);
 async function save(e){e.preventDefault();if(!valid||!changed||busy)return;if(await updateNotifications("SET_PREFERENCES",[],draft))onClose();}
 return <form className="notification-preferences" onSubmit={save}><h2><Settings size={18}/> Notification preferences</h2><p className="notification-muted">Choose which supported sources to show. Notifications are refreshed inside CareerOS; no email, push, browser permission or background delivery. Source records stay unchanged.</p>
 {prefs.map(([field,label])=><label key={field} className="notification-check"><input type="checkbox" checked={draft[field]} disabled={busy} onChange={e=>setDraft({...draft,[field]:e.target.checked})}/> {label}</label>)}
 <label className="notification-field">Reminder lead time<select disabled={busy} value={draft.leadDays} onChange={e=>setDraft({...draft,leadDays:Number(e.target.value)})}>{NOTIFICATION_LEADS.map(n=><option key={n} value={n}>{n===0?"On due date":n===1?"1 day before":n+" days before"}</option>)}</select></label>
 <label className="notification-field">Time zone (IANA)<input list="notification-zones" maxLength={64} value={draft.timeZone} disabled={busy} placeholder="Asia/Kolkata" onChange={e=>setDraft({...draft,timeZone:e.target.value})}/><datalist id="notification-zones">{["Asia/Kolkata","Asia/Dubai","Asia/Singapore","Europe/London","Europe/Paris","America/New_York","America/Los_Angeles","UTC"].map(zone=><option key={zone} value={zone}/>)}</datalist></label>
 {!valid&&<p role="alert" className="notification-error">Choose a valid time zone and reminder lead time.</p>}
 <p className="notification-muted">Date-only reminders use your selected time zone. A saved Application Tracker reminder lead time takes precedence over this setting. Quiet hours and external delivery are not available.</p>
 <div className="notification-actions"><button type="submit" className="notification-primary" disabled={busy||!valid||!changed}><Check size={15}/> Save preferences</button><button type="button" className="notification-button" disabled={busy} onClick={onClose}>Cancel</button></div></form>;
}
export function NotificationFeed({state,status="ALL",category="ALL",search="",compact=false,onNavigate}){
 if(state.status!=="READY"||!state.view)return <NotificationEmpty state={state}/>;
 const entries=filterNotifications(state.view.entries,{status,category,search});
 return <><NotificationSourceNotice view={state.view}/>{entries.length?compact?<div className="notification-feed">{entries.slice(0,5).map(e=><NotificationRow key={e.id} entry={e} view={state.view} disabled={state.busy} compact onNavigate={onNavigate}/>)}</div>:groupNotifications(entries,state.view.today).map(group=><section className="notification-group" key={group.id} aria-label={group.label}><h2>{group.label}</h2><div className="notification-feed">{group.rows.map(e=><NotificationRow key={e.id} entry={e} view={state.view} disabled={state.busy}/>)}</div></section>):<NotificationEmpty state={state} filtered={!!search.trim()||category!=="ALL"||status==="ARCHIVED"||status==="UNREAD"&&state.view.entries.some(e=>!e.archived)}/>}</>;
}
export function NotificationCentreLink({preferences=false,onClick,children}){return <Link className="notification-button" to={preferences?"/notifications?view=preferences":"/notifications"} onClick={onClick}>{children}</Link>}
