import {useState} from "react";
import {Pin,Tag,Plus,X,CalendarClock,CheckCircle2,Download,Archive} from "lucide-react";
import {RecordField,field,secondary} from "../components/private-records/RecordLayout.jsx";
import {tagAdditionError,tagKey} from "../utils/trackerOrganization.js";
import {trackerWeeklyGoal,trackerRequirementFrequency,downloadTrackerCsv,downloadTrackerCalendar} from "../utils/applicationTracker.js";
import {todayIndia} from "../utils/privateRecordInput.js";

export function OrganizationEditor({form,change,issues={}}){
 const [draft,setDraft]=useState(""),[draftError,setDraftError]=useState("");
 const tags=form.tags||[];
 function add(){const error=tagAdditionError(tags,draft);setDraftError(error);if(!error){change("tags",[...tags,draft.trim()]);setDraft("");}}
 return <details className="tracker-disclosure"><summary>Organization & reminders (optional)</summary><label className="tracker-check"><input type="checkbox" checked={Boolean(form.pinned)} onChange={e=>change("pinned",e.target.checked)}/> Pin application</label><p className="tracker-muted">Pinned opportunities appear first in your default list. Pinning does not change the application status.</p><RecordField label="Add tag" error={draftError||issues.tags}><input className={field} maxLength={40} value={draft} onChange={e=>{setDraft(e.target.value);setDraftError("");}} onKeyDown={e=>{if(e.key==="Enter"){e.preventDefault();add();}}} placeholder="Optional personal label"/></RecordField><button type="button" className={secondary} disabled={!draft.trim()||tags.length>=10} onClick={add}><Plus size={16}/> Add tag</button><div className="tracker-tags">{tags.map(t=><span key={t} className="tracker-tag"><Tag size={13}/>{t}<button type="button" aria-label={"Remove tag "+t} onClick={()=>change("tags",tags.filter(x=>x!==t))}><X size={13}/></button></span>)}</div><RecordField label="In-app reminder lead days" error={issues.reminderLeadDays} help="0 = on the recorded date. Blank = no early reminder. No email, push or background notifications."><input type="number" className={field} min="0" max="30" step="1" value={form.reminderLeadDays??""} onChange={e=>change("reminderLeadDays",e.target.value===""?null:Number(e.target.value))}/></RecordField></details>;
}
export function OrganizationBadge({row}){
 return <>{row.pinned&&<span><Pin size={13}/> Pinned</span>}{(row.tags||[]).map(t=><span key={t}><Tag size={12}/>{t}</span>)}</>;
}
export function OrganizationFilter({tags,selectedTags,onTags,pinned,onPinned,disabled}){
 const [tagChoice,setTagChoice]=useState("");
 const available=tags.filter(t=>!selectedTags.some(x=>tagKey(x)===tagKey(t)));
 return <div className="tracker-org-filters"><select className={field} aria-label="Pinned applications" value={pinned} disabled={disabled} onChange={e=>onPinned(e.target.value)}><option value="all">All pin states</option><option value="pinned">Pinned only</option><option value="unpinned">Unpinned only</option></select><select value={tagChoice} disabled={disabled||!available.length} aria-label="Filter by tag" className={field} onChange={e=>{if(e.target.value){onTags([...selectedTags,e.target.value]);setTagChoice("");}}}><option value="">Add tag filter</option>{available.map(t=><option key={tagKey(t)} value={t}>{t}</option>)}</select><div className="tracker-tags">{selectedTags.map(t=><span className="tracker-tag" key={tagKey(t)}>{t}<button disabled={disabled} type="button" aria-label={"Remove tag filter "+t} onClick={()=>onTags(selectedTags.filter(x=>tagKey(x)!==tagKey(t)))}><X size={14}/></button></span>)}</div></div>;
}
export function BulkSelectionBar({count,visibleCount,onAll,onClear,rows,onArchive,busy}){
 const archiveCount=rows.filter(r=>!r.archived).length,restoreCount=rows.filter(r=>r.archived).length;
 return <section className="tracker-bulk" aria-label="Selected application actions"><div className="tracker-line"><strong>{count} selected</strong><div className="tracker-links"><button className={secondary} disabled={busy||!visibleCount||count===visibleCount} onClick={onAll}>Select visible</button><button className={secondary} disabled={busy||!count} onClick={onClear}>Clear selection</button></div></div>{count>0&&<div className="tracker-links"><button className={secondary} disabled={busy||!archiveCount} onClick={()=>onArchive(true)}><Archive size={15}/> Archive selected ({archiveCount})</button><button className={secondary} disabled={busy||!restoreCount} onClick={()=>onArchive(false)}>Restore selected ({restoreCount})</button><button className={secondary} disabled={busy} onClick={()=>downloadTrackerCsv(rows)}><Download size={15}/> Export selected CSV</button><button className={secondary} disabled={busy} onClick={()=>downloadTrackerCalendar(rows)}><Download size={15}/> Export selected calendar</button></div>}<p className="tracker-muted">Only explicitly selected records are changed or exported. Exports exclude notes, private communications and documents; calendar includes recorded dates, event titles, companies and roles.</p></section>;
}
export function WeeklyApplicationTarget({rows,goal,onGoal}){
 const info=trackerWeeklyGoal(rows,goal===""?null:Number(goal),todayIndia());
 return <details className="tracker-disclosure tracker-weekly-goal"><summary><CheckCircle2 size={17}/> Optional weekly submission target</summary><p className="tracker-muted">All opportunity types · {info.weekStart} to {info.weekEnd}. Only actual recorded application dates count.</p><div className="tracker-line"><strong>{info.submitted} recorded submissions this week</strong><RecordField label="Optional personal target"><input type="number" className={field} min="1" max="100" step="1" value={goal} onChange={e=>{const v=e.target.value;if(v===""||/^\d{1,3}$/.test(v)&&Number(v)>=1&&Number(v)<=100)onGoal(v);}} placeholder="No target"/></RecordField>{goal!==""&&<button className={secondary} onClick={()=>onGoal("")}>Clear target</button>}</div>{goal!==""&&<p className="tracker-muted">{info.goal} target · {info.remaining} remaining. Apply only where relevant; no penalty or priority score.</p>}<p className="tracker-muted">Target is browser-session-only and not saved to your account.</p></details>;
}
export function RequirementFrequency({rows}){
 const result=trackerRequirementFrequency(rows);
 return <section className="tracker-subcard"><h3>Recorded requirement frequency</h3><p className="tracker-muted">Recognized documented terms in {result.assessedOpportunities} of {result.opportunities} opportunities with supplied requirements. Not general market demand or verified employer requirements.</p>{!result.terms.length?<p className="tracker-empty">No recognized terms in saved requirements yet.</p>:<div className="tracker-tags">{result.terms.slice(0,16).map(t=><span className="tracker-tag" key={t.label}>{t.label} · {t.count}</span>)}</div>}</section>;
}
export function ReminderNotice({events,onOpen}){
 const relevant=events.filter(e=>e.reminderEligible);
 if(!relevant.length)return null;
 return <section className="tracker-subcard"><h3><CalendarClock size={17}/> In-app reminders</h3><p className="tracker-muted">Based on your saved reminder lead days. Actual event dates remain unchanged; no background alerts.</p><ul className="tracker-event-list">{relevant.slice(0,8).map((e,i)=><li key={e.applicationId+"-"+e.eventId+"-"+i}><CalendarClock size={16}/><div><button className="tracker-title-button" onClick={()=>onOpen(e.applicationId)}>{e.title}</button><p>{e.company} · {e.role}</p></div><span>Due {e.date}<small>Reminder from {e.reminderDate}</small></span></li>)}</ul></section>;
}
