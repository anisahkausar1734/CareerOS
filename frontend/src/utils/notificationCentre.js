export const NOTIFICATION_CATEGORIES=Object.freeze({APPLICATIONS:"Application Tracker",GUIDED_PLANS:"Career Copilot",CREDENTIALS:"Certificates & Achievements",INTERVIEW:"Interview Prep",PROGRESS:"Career Progress"});
export const NOTIFICATION_DEFAULTS=Object.freeze({applications:true,guidedPlans:true,credentials:true,interview:true,progress:true,leadDays:3,timeZone:"Asia/Kolkata"});
export const NOTIFICATION_LEADS=[0,1,3,7];
const identity=/^[0-9a-f]{64}$/;
const recordIdentity=/^[A-Za-z0-9_-]{1,128}$/;
const calendar=value=>typeof value==="string"&&/^\d{4}-\d{2}-\d{2}$/.test(value)&&!Number.isNaN(Date.parse(value+"T00:00:00Z"))&&new Date(value+"T00:00:00Z").toISOString().slice(0,10)===value;
const timestamp=value=>typeof value==="string"&&value.length<=40&&!Number.isNaN(Date.parse(value));
const text=(value,max)=>typeof value==="string"&&value.trim().length>0&&value.length<=max&&!/[\p{Cc}\p{Cf}]/u.test(value);
export function validNotificationPreferences(value){
 if(!value||!["applications","guidedPlans","credentials","interview","progress"].every(k=>typeof value[k]==="boolean")||!NOTIFICATION_LEADS.includes(value.leadDays)||typeof value.timeZone!=="string"||value.timeZone.length>64)return false;
 try{new Intl.DateTimeFormat("en",{timeZone:value.timeZone});return true;}catch{return false;}
}
export function notificationPath(entry){
 if(!entry)return null;
 if(entry.path==="/application-tracker"&&entry.category==="APPLICATIONS")return entry.recordId&&recordIdentity.test(entry.recordId)?"/application-tracker?application="+encodeURIComponent(entry.recordId):"/application-tracker";
 if(entry.path==="/copilot?tab=guidance"&&entry.category==="GUIDED_PLANS")return entry.path;
 if(entry.path==="/profile"&&entry.category==="CREDENTIALS")return entry.path;
 if(entry.path==="/interview-prep"&&entry.category==="INTERVIEW")return entry.path;
 if(entry.path==="/progress"&&entry.category==="PROGRESS")return entry.path;
 return null;
}
export function validNotificationView(value){
 if(!value||!Number.isSafeInteger(value.revision)||value.revision<0||value.revision>1_000_000_000||!timestamp(value.observedAt)||!calendar(value.today)||!validNotificationPreferences(value.preferences)||value.timeZone!==value.preferences.timeZone||!Array.isArray(value.entries)||value.entries.length>100||typeof value.truncated!=="boolean"||!Array.isArray(value.unavailableCategories)||value.unavailableCategories.some(c=>!Object.hasOwn(NOTIFICATION_CATEGORIES,c)))return null;
 const valid=value.entries.every(e=>e&&identity.test(e.id)&&Object.hasOwn(NOTIFICATION_CATEGORIES,e.category)&&/^[A-Z_]{1,60}$/.test(e.kind)&&text(e.title,200)&&text(e.message,600)&&["HIGH","NORMAL","LOW"].includes(e.priority)&&(e.dueDate==null||calendar(e.dueDate))&&(e.occurredAt==null||timestamp(e.occurredAt))&&typeof e.read==="boolean"&&typeof e.archived==="boolean"&&notificationPath(e));
 const ids=new Set(value.entries.map(e=>e?.id));
 if(!valid||ids.size!==value.entries.length||value.unreadCount!==value.entries.filter(e=>!e.read&&!e.archived).length)return null;
 return {...value,entries:value.entries.map(e=>({...e,path:notificationPath(e)}))};
}
export function filterNotifications(entries,{status="ALL",category="ALL",search=""}={}){
 const keyword=typeof search==="string"?search.trim().slice(0,100).toLocaleLowerCase():"";
 return entries.filter(e=>(status==="ARCHIVED"?e.archived:!e.archived&&(status!=="UNREAD"||!e.read))&&(category==="ALL"||e.category===category)&&(!keyword||[e.title,e.message,NOTIFICATION_CATEGORIES[e.category],e.dueDate].some(t=>typeof t==="string"&&t.toLocaleLowerCase().includes(keyword))));
}
export function notificationWhen(entry,today,observedAt){
 if(calendar(entry.dueDate)&&calendar(today)){
  const days=Math.round((Date.parse(entry.dueDate+"T00:00:00Z")-Date.parse(today+"T00:00:00Z"))/86400000);
  return days===0?"Due today":days===1?"Tomorrow":days>1?"Due in "+days+" days":days===-1?"1 day overdue":(-days)+" days overdue";
 }
 if(timestamp(entry.occurredAt)&&timestamp(observedAt)){
  const hours=Math.max(0,(Date.parse(observedAt)-Date.parse(entry.occurredAt))/3600000);
  return hours<1?"Within the last hour":hours<24?Math.floor(hours)+"h ago":Math.floor(hours/24)+"d ago";
 }
 return "Recorded event";
}
export function groupNotifications(rows,today){
 const groups=[["OVERDUE","Past due / overdue"],["TODAY","Today"],["UPCOMING","Upcoming"],["RECENT","Recorded activity"]];
 const result=new Map(groups.map(([id,label])=>[id,{id,label,rows:[]}]));
 for(const e of rows){const bucket=!e.dueDate?"RECENT":e.dueDate<today?"OVERDUE":e.dueDate===today?"TODAY":"UPCOMING";result.get(bucket).rows.push(e);}
 return [...result.values()].filter(g=>g.rows.length);
}
