import {useEffect,useRef,useState} from "react";
import {Bell,Settings,ArrowRight} from "lucide-react";
import {NotificationFeed,NotificationCentreLink,MarkAll} from "./NotificationUi.jsx";
import {refreshNotifications,useNotificationState} from "./notificationStore.js";
import {getAccount,subscribeAccount} from "../../services/session.js";
import {useSyncExternalStore} from "react";

export default function NotificationBell(){
 const account=useSyncExternalStore(subscribeAccount,getAccount,getAccount);
 const state=useNotificationState(),root=useRef(null),trigger=useRef(null);
 const [open,setOpen]=useState(false),[status,setStatus]=useState("ALL");
 const unread=state.status==="READY"?state.view.unreadCount:null;
 const incomplete=state.view&&(state.view.truncated||state.view.unavailableCategories.length>0);
 useEffect(()=>{if(account)refreshNotifications();},[account]);
 useEffect(()=>{if(!open)return;function outside(e){if(!root.current?.contains(e.target))setOpen(false);}document.addEventListener("pointerdown",outside);return()=>document.removeEventListener("pointerdown",outside);},[open]);
 function close(){setOpen(false);}
 function toggle(){if(open)close();else{setStatus("ALL");setOpen(true);refreshNotifications({force:true});}}
 return <div className="notification-bell-wrap" ref={root} onKeyDown={e=>{if(e.key==="Escape"&&open){e.preventDefault();close();trigger.current?.focus();}}}>
  <button type="button" className="notification-bell" ref={trigger} aria-label={unread?"Notifications, "+unread+" unread"+(incomplete?" among shown notifications":""):"Notifications"} aria-expanded={open} aria-controls="career-notification-dropdown" onClick={toggle}><Bell size={21}/>{unread>0&&<span className="notification-count" aria-hidden="true">{unread>99?"99+":unread}</span>}</button>
  {open&&<section id="career-notification-dropdown" className="notification-dropdown" aria-label="Notification dropdown">
   <div className="notification-dropdown-heading"><div><h2>Notifications</h2>{unread!==null&&<p className="notification-muted">{unread} unread{incomplete?" among shown":""}</p>}</div><NotificationCentreLink preferences onClick={close}><Settings size={16}/><span className="sr-only">Notification preferences</span></NotificationCentreLink></div>
   <div className="notification-actions"><div className="notification-tabs" role="group" aria-label="Notification status">{[["ALL","All"],["UNREAD","Unread"]].map(([id,label])=><button type="button" key={id} aria-pressed={status===id} onClick={()=>setStatus(id)}>{label}</button>)}</div><MarkAll state={state}/></div>
   <div className="notification-dropdown-feed"><NotificationFeed state={state} status={status} compact onNavigate={close}/></div>
   <NotificationCentreLink onClick={close}>View all notifications <ArrowRight size={16}/></NotificationCentreLink>
  </section>}
 </div>;
}
