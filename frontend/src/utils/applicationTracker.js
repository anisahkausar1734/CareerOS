import {assessOpportunity} from './opportunityAssessment.js';
// Deterministic calculations on authorized tracker rows; no provider calls.
export const APPLICATION_STATUSES=Object.freeze('SAVED INTERESTED EXPLORING PREPARING READY APPLIED PENDING UNDER_REVIEW SHORTLISTED ASSESSMENT ASSESSMENT_COMPLETED INTERVIEW INTERVIEW_IN_PROGRESS INTERVIEW_COMPLETED FINAL_DECISION OFFER WAITLISTED ON_HOLD REJECTED WITHDRAWN EXPIRED CLOSED ACCEPTED DECLINED OFFER_EXPIRED OFFER_WITHDRAWN PRE_JOINING JOINED INTERNSHIP_IN_PROGRESS INTERNSHIP_COMPLETED PPO'.split(' '));
export const BOARD_GROUPS=Object.freeze(['Interested','Preparing','Applied','Selection process','Offers','Closed']);
const groupStates=['SAVED INTERESTED EXPLORING','PREPARING READY','APPLIED PENDING UNDER_REVIEW','SHORTLISTED ASSESSMENT ASSESSMENT_COMPLETED INTERVIEW INTERVIEW_IN_PROGRESS INTERVIEW_COMPLETED FINAL_DECISION WAITLISTED ON_HOLD','OFFER PPO ACCEPTED PRE_JOINING','REJECTED WITHDRAWN EXPIRED CLOSED DECLINED OFFER_EXPIRED OFFER_WITHDRAWN JOINED INTERNSHIP_IN_PROGRESS INTERNSHIP_COMPLETED'].map(s=>new Set(s.split(' ')));
const labels={PREPARING:'Preparing to apply',READY:'Ready to apply',PENDING:'Awaiting response',ASSESSMENT:'Assessment scheduled',INTERVIEW:'Interview scheduled',FINAL_DECISION:'Awaiting final decision',OFFER:'Offer received',ACCEPTED:'Offer accepted',DECLINED:'Offer declined',EXPIRED:'Opportunity expired',PPO:'Pre-placement offer'};
const clean=v=>typeof v==='string'?v.trim():'';const norm=v=>clean(v).toUpperCase();const key=v=>clean(v).toLowerCase();const array=v=>Array.isArray(v)?v:[];const words=s=>new Set(s.split(' '));
const closed=words('REJECTED WITHDRAWN EXPIRED CLOSED DECLINED OFFER_EXPIRED OFFER_WITHDRAWN INTERNSHIP_COMPLETED');
const responses=words('SHORTLISTED ASSESSMENT ASSESSMENT_COMPLETED INTERVIEW INTERVIEW_IN_PROGRESS INTERVIEW_COMPLETED FINAL_DECISION WAITLISTED REJECTED OFFER PPO ACCEPTED DECLINED OFFER_EXPIRED OFFER_WITHDRAWN');
const interviewStates=words('INTERVIEW INTERVIEW_IN_PROGRESS INTERVIEW_COMPLETED'),assessmentStates=words('ASSESSMENT ASSESSMENT_COMPLETED'),offerStates=words('OFFER PPO ACCEPTED DECLINED OFFER_EXPIRED OFFER_WITHDRAWN'),joinedStates=words('JOINED INTERNSHIP_IN_PROGRESS INTERNSHIP_COMPLETED');
const interviewRounds=words('TECHNICAL_INTERVIEW MANAGERIAL_INTERVIEW HR_INTERVIEW BEHAVIORAL_INTERVIEW FINAL_INTERVIEW HR MANAGERIAL'),assessmentRounds=words('ONLINE_ASSESSMENT APTITUDE_ASSESSMENT LOGICAL_REASONING CODING_ASSESSMENT TECHNICAL_ASSESSMENT TAKE_HOME_ASSIGNMENT LABORATORY_ASSESSMENT CASE_STUDY GROUP_DISCUSSION');
const completedRounds=words('COMPLETED PASSED FAILED CLEARED NOT_CLEARED AWAITING_RESULT');
const recordedRounds=words('SCHEDULED RESCHEDULED IN_PROGRESS COMPLETED PASSED FAILED CLEARED NOT_CLEARED AWAITING_RESULT'),openRounds=words('PLANNED NOT_SCHEDULED SCHEDULED RESCHEDULED IN_PROGRESS PENDING AWAITING_RESULT');
function unique(rows){const seen=new Set();return array(rows).filter(r=>r&&typeof r.id==='string'&&r.id.trim()&&!seen.has(r.id)&&seen.add(r.id));}
export const statusLabel=v=>APPLICATION_STATUSES.includes(norm(v))?(labels[norm(v)]||norm(v).replaceAll('_',' ').toLowerCase().replace(/^./,s=>s.toUpperCase())):'Not recorded';
export const statusGroup=v=>BOARD_GROUPS[groupStates.findIndex(g=>g.has(norm(v)))]||'Unclassified';
export function applicationType(row){const t=norm(typeof row==='string'?row:row?.opportunityType);return ['INTERNSHIP','JOB','OTHER'].includes(t)?t:'UNKNOWN';}
export function trackerDate(v){if(typeof v!=='string'||!/^\d{4}-\d{2}-\d{2}$/.test(v)||+v.slice(0,4)<1900||+v.slice(0,4)>2100)return null;const d=new Date(v+'T00:00:00Z');return Number.isFinite(d.getTime())&&d.toISOString().slice(0,10)===v?v:null;}
function todayIndia(){const p=new Intl.DateTimeFormat('en-IN',{timeZone:'Asia/Kolkata',year:'numeric',month:'2-digit',day:'2-digit'}).formatToParts(new Date());return ['year','month','day'].map(t=>p.find(x=>x.type===t)?.value).join('-');}
const current=r=>norm(r.status),active=r=>r.archived!==true&&!closed.has(current(r)),intersects=(a,b)=>[...a].some(x=>b.has(x));
function facts(row){const history=new Set([current(row),...array(row.statusHistory).flatMap(x=>[norm(x?.from),norm(x?.to)])]);const rounds=array(row.rounds).filter(x=>x&&recordedRounds.has(norm(x.status)));const interview=intersects(history,interviewStates)||rounds.some(x=>interviewRounds.has(norm(x.type))),assessment=intersects(history,assessmentStates)||rounds.some(x=>assessmentRounds.has(norm(x.type)));const structuredOffer=words('RECEIVED CONSIDERING ACCEPTED DECLINED EXPIRED WITHDRAWN').has(norm(row.offerDetails?.status));const finished=array(row.rounds).filter(x=>x&&completedRounds.has(norm(x.status)));const interviewCompleted=history.has('INTERVIEW_COMPLETED')||finished.some(x=>interviewRounds.has(norm(x.type))),assessmentCompleted=history.has('ASSESSMENT_COMPLETED')||finished.some(x=>assessmentRounds.has(norm(x.type)));return {interviewCompleted,assessmentCompleted,submitted:!!trackerDate(row.applicationDate)||intersects(history,groupStates[2]),interview,assessment,offer:intersects(history,offerStates)||structuredOffer,accepted:history.has('ACCEPTED')||norm(row.offerDetails?.status)==='ACCEPTED',joined:intersects(history,joinedStates),response:intersects(history,responses)||structuredOffer||interviewCompleted||assessmentCompleted||array(row.communications).some(x=>x?.responseRecorded===true&&trackerDate(x.date)),rejected:history.has('REJECTED'),withdrawn:history.has('WITHDRAWN')};}
const priorityRank=v=>({HIGH:0,MEDIUM:1,LOW:2})[norm(v)]??3;
export function trackerEvents(rows){const events=[];for(const r of unique(rows)){if(!active(r))continue;const s=current(r),append=(id,title,date,kind)=>{if(trackerDate(date)&&clean(title))events.push({applicationId:r.id,eventId:id,title:clean(title),date,kind,company:clean(r.company),role:clean(r.role)});};if((groupStates[0].has(s)||groupStates[1].has(s))&&!facts(r).submitted)append('deadline','Application deadline',r.deadline,'deadline');for(const t of array(r.tasks))if(t?.completed===false)append('task:'+clean(t.id),t.title,t.dueDate,'task');for(const x of array(r.rounds))if(x&&openRounds.has(norm(x.status)))append('round:'+clean(x.id),x.title,x.date,interviewRounds.has(norm(x.type))?'interview':assessmentRounds.has(norm(x.type))?'assessment':'round');for(const c of array(r.communications))if(c?.followUpDone!==true&&clean(c.id))append('communication:'+clean(c.id),'Communication follow-up',c.followUpDate,'communication');if(s==='OFFER'||s==='PPO')append('offer','Offer decision deadline',r.offer?.decisionDeadline,'offer');if(['OFFER','PPO','ACCEPTED','PRE_JOINING'].includes(s))append('joining','Joining / start date',r.offer?.joiningDate,'joining');}return events.sort((a,b)=>a.date.localeCompare(b.date)||a.applicationId.localeCompare(b.applicationId)||a.eventId.localeCompare(b.eventId));}
export function trackerPriorities(rows,today=todayIndia()){const day=trackerDate(today)||todayIndia(),p=new Map(unique(rows).map(r=>[r.id,priorityRank(r.priority)]));return trackerEvents(rows).map(e=>({...e,urgency:e.date<day?'overdue':e.date===day?'today':'upcoming'})).sort((a,b)=>a.date.localeCompare(b.date)||p.get(a.applicationId)-p.get(b.applicationId)||a.eventId.localeCompare(b.eventId));}
export function trackerMatchesMetric(row,metricKey,today=todayIndia()){return unique([row]).length===1&&Number(trackerMetrics([row],today)[metricKey])>0;}
export function trackerMetrics(rows,today=todayIndia()){const records=unique(rows),all=records.map(row=>({row,...facts(row)})),n=f=>all.filter(f).length;return {total:records.length,preparing:n(x=>active(x.row)&&groupStates[1].has(current(x.row))),submitted:n(x=>x.submitted),active:n(x=>active(x.row)&&[2,3,4].some(i=>groupStates[i].has(current(x.row)))),assessments:n(x=>x.assessment),interviews:n(x=>x.interview),offers:n(x=>x.offer),upcoming:trackerEvents(records).filter(e=>e.date>=(trackerDate(today)||todayIndia())).length,pendingTasks:records.filter(active).reduce((n,r)=>n+array(r.tasks).filter(x=>x?.completed===false&&clean(x.title)).length,0)};}
// Only explicit submission evidence enters conversion denominators. Rows with
// skipped interview/offer/response stages do not invent intermediate events.
export function trackerInsights(rows){const cohort=unique(rows).map(row=>({row,...facts(row)})).filter(x=>x.submitted),sources=new Map();for(const x of cohort){const source=clean(x.row.source)||'Not recorded',k=key(source),g=sources.get(k)||{source,submitted:0,responses:0,interviews:0,offers:0};g.submitted++;if(x.response)g.responses++;if(x.interview)g.interviews++;if(x.offer)g.offers++;sources.set(k,g);}const n=f=>cohort.filter(f).length;return {submitted:cohort.length,responses:n(x=>x.response),interviews:n(x=>x.interview),interviewsCompleted:n(x=>x.interviewCompleted),assessmentsCompleted:n(x=>x.assessmentCompleted),offers:n(x=>x.offer),accepted:n(x=>x.accepted),joined:n(x=>x.joined),rejected:n(x=>x.rejected),withdrawn:n(x=>x.withdrawn),pending:n(x=>[2,3].some(i=>groupStates[i].has(current(x.row)))),unknownPending:n(x=>!APPLICATION_STATUSES.includes(current(x.row))||[0,1].some(i=>groupStates[i].has(current(x.row)))),sourceCounts:[...sources.values()].sort((a,b)=>b.submitted-a.submitted||a.source.localeCompare(b.source))};}
export function filterApplications(rows,{type='',status='',search='',priority='',archived='active',sort='updated',tags=[],pinned='all'}={}){const t=norm(type),s=norm(status),p=norm(priority),q=key(search),list=unique(rows).filter(r=>(archived==='all'||(archived==='archived'?(r.archived===true):(r.archived!==true)))&&(pinned==='all'||(pinned==='pinned'?r.pinned===true:pinned==='unpinned'?r.pinned!==true:true))&&array(tags).map(key).filter(Boolean).every(tag=>array(r.tags).some(value=>key(value)===tag))&&(!t||applicationType(r)===t)&&(!s||s===current(r)||key(statusGroup(current(r)))===key(status))&&(!p||norm(r.priority)===p)&&(!q||[r.company,r.role,r.location,r.source,r.notes,...array(r.tags),applicationType(r),statusLabel(r.status)].some(x=>key(x).includes(q))));const date=(a,b,k)=>(trackerDate(b[k])||'').localeCompare(trackerDate(a[k])||'');const cmp=(a,b)=>{switch(sort){case 'pinned':return Number(b.pinned===true)-Number(a.pinned===true)||date(a,b,'updatedDate');case 'saved':case 'added':case 'savedDate':return date(a,b,'savedDate');case 'application':case 'applicationDate':return date(a,b,'applicationDate');case 'deadline':return (trackerDate(a.deadline)||'9999-12-31').localeCompare(trackerDate(b.deadline)||'9999-12-31');case 'priority':return priorityRank(a.priority)-priorityRank(b.priority);case 'company':return clean(a.company).localeCompare(clean(b.company));case 'role':return clean(a.role).localeCompare(clean(b.role));case 'next':case 'nextAction':return (trackerEvents([a])[0]?.date||'9999-12-31').localeCompare(trackerEvents([b])[0]?.date||'9999-12-31');default:return Number(b.pinned===true)-Number(a.pinned===true)||date(a,b,'updatedDate');}};return list.sort((a,b)=>cmp(a,b)||a.id.localeCompare(b.id));}
const csvCell=value=>{let s=String(value??'');if(/^[\s\uFEFF\p{Cc}\p{Cf}]*[=+\-@]/u.test(s.normalize('NFKC'))||/^[\t\r\n]/.test(s))s="'"+s;return '"'+s.replace(/"/g,'""')+'"';};
export function trackerCsv(rows){const columns=['Company','Role','Opportunity type','Status','Priority','Applied date','Deadline','Location','Source','Archived','Saved date','Updated date'];return [columns,...unique(rows).map(r=>[r.company,r.role,applicationType(r),statusLabel(r.status),r.priority,trackerDate(r.applicationDate),trackerDate(r.deadline),r.location,r.source,r.archived===true?'Yes':'No',trackerDate(r.savedDate),trackerDate(r.updatedDate)])].map(r=>r.map(csvCell).join(',')).join('\r\n')+'\r\n';}
const esc=v=>String(v??'').replace(/\\/g,'\\\\').replace(/\r\n|[\r\n]/g,'\\n').replace(/;/g,'\\;').replace(/,/g,'\\,').replace(/[\p{Cc}\p{Cf}]/gu,'');
function fold(line){const encoder=new TextEncoder(),lines=[];let part='',bytes=0;for(const cp of line){const size=encoder.encode(cp).length;if(bytes+size>75){lines.push(part);part=' ';bytes=1;}part+=cp;bytes+=size;}lines.push(part);return lines.join('\r\n');}
function uid(value){let a=2166136261,b=2246822519;for(const code of new TextEncoder().encode(value)){a=Math.imul(a^code,16777619);b=Math.imul(b^code,3266489917);}return (a>>>0).toString(16).padStart(8,'0')+(b>>>0).toString(16).padStart(8,'0');}
const compact=d=>d.replaceAll('-','');
function tomorrow(d){const next=new Date(d+'T00:00:00Z');next.setUTCDate(next.getUTCDate()+1);return next.toISOString().slice(0,10);}
export function trackerCalendar(rows,now=new Date()){const stamp=now.toISOString().replace(/[-:]/g,'').replace(/\.\d{3}Z$/,'Z'),lines=['BEGIN:VCALENDAR','VERSION:2.0','PRODID:-//CareerOS//Private tracker calendar//EN','CALSCALE:GREGORIAN'];for(const e of trackerEvents(rows))lines.push('BEGIN:VEVENT','UID:'+uid(e.applicationId+':'+e.eventId)+'@careeros.local','DTSTAMP:'+stamp,'DTSTART;VALUE=DATE:'+compact(e.date),'DTEND;VALUE=DATE:'+compact(tomorrow(e.date)),'SUMMARY:'+esc([e.title,e.company,e.role].filter(Boolean).join(' · ')),'END:VEVENT');return [...lines,'END:VCALENDAR'].map(fold).join('\r\n')+'\r\n';}
function download(content,name,type){if(typeof document==='undefined')return false;const url=URL.createObjectURL(new Blob([content],{type})),a=document.createElement('a');a.href=url;a.download=name;a.click();setTimeout(()=>URL.revokeObjectURL(url),1000);return true;}
export const downloadTrackerCsv=rows=>download(trackerCsv(rows),'careeros-applications.csv','text/csv;charset=utf-8');
export const downloadTrackerCalendar=rows=>download(trackerCalendar(rows),'careeros-application-calendar.ics','text/calendar;charset=utf-8');

// Preserve the student's exact amounts and conditions. Group comparable quotes;
// never convert currencies, annualize, calculate take-home pay or rank offers.
const currencyValid=v=>/^[A-Z]{3}$/.test(v);
const amountValid=v=>typeof v==='string'&&/^\d{1,12}(?:\.\d{1,4})?$/.test(v.trim());
const periods=words('MONTH YEAR TOTAL HOUR DAY WEEK');
const bases=words('STIPEND FIXED CTC TOTAL BASE');
const offerStatuses=words('RECEIVED CONSIDERING ACCEPTED DECLINED EXPIRED WITHDRAWN UNKNOWN');
const offerFields=['amount','currency','period','basis','status','receivedDate','fixedPay','variablePay','benefits','workConditions','learningMentorship','joiningConditions'];
export function compareOffers(rows){
  const offers=[],groups=new Map();
  for(const row of unique(rows)){
    const stored=row.offerDetails;
    if(!stored&&!row.offer&&!offerStates.has(current(row)))continue;
    const details=Object.fromEntries(offerFields.map(field=>[field,clean(stored?.[field])||null]));
    if(!offerStatuses.has(norm(details.status)))details.status=null;
    const currency=norm(details.currency),period=norm(details.period),basis=norm(details.basis);
    const groupKey=amountValid(details.amount)&&currencyValid(currency)&&periods.has(period)&&bases.has(basis)?[currency,period,basis].join('|'):null;
    offers.push({applicationId:row.id,company:clean(row.company),role:clean(row.role),details,comparableGroup:groupKey,legacyCompensation:clean(row.offer?.compensation)||null});
    if(groupKey){const group=groups.get(groupKey)||{key:groupKey,currency,period,basis,applicationIds:[]};group.applicationIds.push(row.id);groups.set(groupKey,group);}
  }
  return {offers,groups:[...groups.values()],uncomparableCount:offers.filter(o=>!o.comparableGroup).length};
}

// Suggestions describe actions, never student readiness or proven eligibility.
// Completed tasks also suppress duplicate suggestions.
export function suggestTrackerTasks(row){
  if(!row||!active(row))return [];
  const tasks=new Set(array(row.tasks).map(t=>key(t?.title)));
  const result=[];
  const add=(id,title,reason,path)=>{if(!tasks.has(key(title)))result.push({key:id,title,reason,path});};
  const status=current(row),type=applicationType(row),submitted=facts(row).submitted;
  if(!submitted&&[0,1].some(i=>groupStates[i].has(status))){
    add('requirements','Review opportunity requirements',clean(row.requirements)?'Compare the supplied criteria with your own documented evidence.':'Find and record the actual opportunity criteria before deciding whether to apply.','/application-tracker');
    add('resume','Review resume for this opportunity','Check relevant wording and evidence before submitting.','/resume-center');
    if(type==='INTERNSHIP')add('availability','Confirm internship availability','Check the documented dates, duration and your availability.','/application-tracker');
    if(type==='JOB')add('job-conditions','Confirm job eligibility and conditions','Check the documented qualifications, location and start conditions.','/application-tracker');
    if(type==='OTHER'||type==='UNKNOWN')add('clarify-type','Clarify opportunity type and criteria','The tracker does not establish a standard hiring process for this opportunity.','/application-tracker');
  }
  if(submitted&&groupStates[2].has(status))add('check-response','Check application status','Check your own records for a response; no message will be sent.','/application-tracker');
  for(const round of array(row.rounds)){
    if(!openRounds.has(norm(round?.status)))continue;
    if(interviewRounds.has(norm(round.type)))add('interview','Practice for recorded interview','Review the documented format and practice suitable questions.','/interview-prep');
    if(assessmentRounds.has(norm(round.type)))add('assessment','Prepare for recorded assessment','Review the actual assessment format and relevant skills.','/skill-gap');
  }
  if(interviewStates.has(status))add('interview','Practice for recorded interview','Review the documented interview format and practice suitable questions.','/interview-prep');
  if(assessmentStates.has(status))add('assessment','Prepare for recorded assessment','Review the actual assessment format and relevant skills.','/skill-gap');
  if(status==='OFFER'||status==='PPO'||['RECEIVED','CONSIDERING'].includes(norm(row.offerDetails?.status)))add('offer','Review offer conditions','Check the recorded compensation terms, dates and written conditions before deciding.','/application-tracker');
  if(status==='ACCEPTED'||status==='PRE_JOINING')add('joining','Confirm joining requirements','Check the actual start date and any documented joining conditions.','/application-tracker');
  return [...new Map(result.map(t=>[t.key,t])).values()];
}

// Editable drafts only; all unknown personal/contact/signature facts remain placeholders.
// No automatic linking, sending, clipboard or network behavior.
export function trackerMessageDraft(row,kind){
  const role=clean(row?.role)||'[opportunity title]',company=clean(row?.company)||'[organization]';
  const greeting='Hello [recipient name],\n\n',sign='\n\nThank you,\n[your name]';
  const drafts={
    FOLLOW_UP:['Application status inquiry',`I am writing to ask whether there is an update on my application for ${role} at ${company}. Please let me know if any further information is needed.`],
    THANK_YOU:['Thank you for your time',`Thank you for taking the time to discuss the ${role} opportunity at ${company}. I appreciate the opportunity to learn more. [Add a specific, truthful detail from the conversation, if applicable.]`],
    CLARIFICATION:['Question about opportunity requirements',`I would like to clarify the following requirement for ${role} at ${company}: [insert exact question]. Could you please confirm?`],
    OFFER_QUESTIONS:['Questions about offer terms',`Thank you for sharing the offer information for ${role} at ${company}. Before making a decision, could you clarify [insert exact questions]?`],
    ACCEPTANCE:['Draft offer acceptance',`I would like to confirm my acceptance of the written offer for ${role} at ${company}, subject to the terms and start date confirmed in writing. [Confirm exact terms and date before sending.]`],
    DECLINE:['Draft offer decline',`Thank you for the offer for ${role} at ${company}. After consideration, I have decided to decline. [Add an optional truthful reason if you wish.]`],
    WITHDRAWAL:['Application withdrawal request',`I would like to withdraw my application for ${role} at ${company}. Thank you for your time and consideration.`]
  };
  const draft=Object.hasOwn(drafts,kind)?drafts[kind]:null;
  return draft?{subject:draft[0],body:greeting+draft[1]+sign}:null;
}

// Reminder windows are a local view of recorded dates, not scheduled notifications.
function dateShift(value,days){const date=new Date(value+'T00:00:00Z');date.setUTCDate(date.getUTCDate()+days);return date.toISOString().slice(0,10);}
export function trackerReminderEvents(rows,today=todayIndia()){
 const day=trackerDate(today)||todayIndia(),lookup=new Map(unique(rows).map(row=>[row.id,row]));
 return trackerPriorities(rows,day).map(event=>{
   const lead=lookup.get(event.applicationId)?.reminderLeadDays;
   const valid=Number.isInteger(lead)&&lead>=0&&lead<=30;
   const reminderLeadDays=valid?lead:null;
   const reminderDate=valid?dateShift(event.date,-lead):null;
   return {...event,reminderLeadDays,reminderDate,reminderEligible:valid&&reminderDate<=day};
 });
}
export function trackerWeekDays(value=todayIndia()){
 const day=trackerDate(value)||todayIndia(),weekday=new Date(day+'T00:00:00Z').getUTCDay(),monday=dateShift(day,-((weekday+6)%7));
 return Array.from({length:7},(_,index)=>dateShift(monday,index));
}
export function trackerWeeklyGoal(rows,goal,today=todayIndia()){
 const days=trackerWeekDays(today),weekStart=days[0],weekEnd=days[6],day=trackerDate(today)||todayIndia();
 const submitted=unique(rows).filter(r=>{const date=trackerDate(r.applicationDate);return date&&date>=weekStart&&date<=weekEnd&&date<=day;}).length;
 const valid=Number.isInteger(goal)&&goal>=1&&goal<=100?goal:null;
 return {weekStart,weekEnd,submitted,goal:valid,remaining:valid===null?null:Math.max(0,valid-submitted)};
}

// Count only recognized technical terms found in explicitly supplied requirement
// text. This is a summary of private saved listings, not market demand. Each
// opportunity contributes at most once per term; optional/alternative terms are
// mentions, not assertions that every alternative is mandatory.
export function trackerRequirementFrequency(rows){
 const counts=new Map();let opportunities=0,assessedOpportunities=0,mandatoryKnownOpportunities=0;
 for(const row of unique(rows)){
  const source=clean(row.requirements);
  if(!source||source.length>5000)continue;
  const result=assessOpportunity({listing:source});
  if(!result.valid)continue;
  opportunities++;
  const seen=new Map(),mandatory=new Set();
  for(const criterion of array(result.requirements)){
   if(!['required','preferred','responsibilities','jd'].includes(criterion.kind))continue;
   if(criterion.conflicting||criterion.duplicate)continue;
   // Negated/uncertain clauses must not be presented as desired skill evidence.
   if(/\b(?:not required|not mandatory|not needed|no experience|without|not necessary|does not require|unless|except)\b/i.test(criterion.source))continue;
   for(const term of array(criterion.terms)){
    if(!term.key||!term.label)continue;
    seen.set(term.key,term.label);
    if(criterion.kind==='required'&&!criterion.needsManual&&criterion.relation!=='OR')mandatory.add(term.key);
   }
  }
  if(seen.size)assessedOpportunities++;
  if(mandatory.size)mandatoryKnownOpportunities++;
  for(const [id,label] of seen){const value=counts.get(id)||{label,count:0,mandatoryCount:0};value.count++;if(mandatory.has(id))value.mandatoryCount++;counts.set(id,value);}
 }
 return {opportunities,assessedOpportunities,mandatoryKnownOpportunities,terms:[...counts.values()].sort((a,b)=>b.count-a.count||a.label.localeCompare(b.label))};
}
