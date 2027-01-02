import {textError} from "./inputValidation.js";
export const PRACTICE_MODES=["GUIDED","SIMULATION"];
export const PRACTICE_LEVELS=["Beginner","Intermediate","Advanced","Mixed"];
export const modeLabel=v=>v==="SIMULATION"?"Interview simulation":"Guided practice";
export const dateLabel=v=>{if(!v)return "Not recorded";const d=new Date(v);return Number.isNaN(d.valueOf())?"Not recorded":d.toLocaleDateString("en-IN");};
export const REVIEW_STATES=["NEEDS_PRACTICE","OK","CONFIDENT"];
export const emptyPractice=()=>({source:"GENERAL",role:"",level:"Beginner",targetType:"General preparation",category:"MIXED",mode:"GUIDED",count:5,minutes:"",company:"",requirements:"",applicationId:"",roundId:"",projectId:"",resumeKey:"",useProfile:false});
export const resumeKey=r=>r?JSON.stringify([r.source,r.recordId??null,r.uploadedAt]):"";
const id=v=>typeof v==="string"&&/^[A-Za-z0-9._-]{1,160}$/.test(v)&&![".",".."].includes(v);
const text=v=>typeof v==="string"?v:"";
export function resumeChoices(primary,portfolio){
 const choices=[];
 if(primary&&typeof primary.resumeFileName==="string"&&typeof primary.uploadedAt==="string"&&primary.uploadedAt)choices.push({source:"PRIMARY",recordId:null,fileName:primary.resumeFileName,uploadedAt:primary.uploadedAt});
 for(const r of Array.isArray(portfolio)?portfolio:[])if((r?.kind==null||r.kind==="PDF")&&id(r.recordId)&&typeof r.fileName==="string"&&typeof r.uploadedAt==="string"&&r.uploadedAt)choices.push({source:"PORTFOLIO",recordId:r.recordId,fileName:r.fileName,uploadedAt:r.uploadedAt});
 return choices;
}
export function validBank(data){
 if(!data||typeof data.version!=="string"||!Array.isArray(data.questions)||!data.questions.length||data.questions.length>600)return false;
 const ids=new Set();
 return data.questions.every(q=>q&&id(q.id)&&!ids.has(q.id)&&ids.add(q.id)&&typeof q.prompt==="string"&&typeof q.category==="string"&&typeof q.topic==="string"&&typeof q.level==="string"&&["OBJECTIVE","WRITTEN"].includes(q.kind)&&Array.isArray(q.checkpoints)&&Array.isArray(q.options)&&(q.kind!=="OBJECTIVE"||q.options.length>=2&&q.options.every(o=>id(o.id)&&typeof o.label==="string")));
}
export function ownedPracticeContext(config,{profile,applications,projects,resumes}={}){
 const c={role:text(config.role).trim(),level:config.level,studentStage:config.useProfile?text(profile?.currentYear).trim():"",targetType:text(config.targetType).trim()};
 if(textError(c.role,{label:"Role",max:120})||textError(c.studentStage,{label:"Academic stage",max:40})||textError(c.targetType,{label:"Purpose",max:80})||!PRACTICE_LEVELS.includes(c.level))return null;
 if(config.source==="APPLICATION"){
  const a=(applications||[]).find(x=>x.id===config.applicationId);if(!a)return null;c.applicationId=a.id;
  if(config.roundId){const r=(a.rounds||[]).find(x=>x.id===config.roundId);if(!r)return null;c.roundId=r.id;}
 }
 if(config.source==="PROJECT"){const p=(projects||[]).find(x=>x.id===config.projectId);if(!p)return null;c.projectId=p.id;}
 if(config.source==="RESUME"||config.source==="APPLICATION"&&config.resumeKey){const r=(resumes||[]).find(x=>resumeKey(x)===config.resumeKey);if(!r)return null;c.resumeSource=r.source;c.resumeRecordId=r.recordId??null;c.resumeUploadedAt=r.uploadedAt;}
 return c;
}
export function practicePayload({config,context,bank,questionIds,operationId}){
 if(!context||!validBank(bank)||!PRACTICE_MODES.includes(config.mode)||!Array.isArray(questionIds)||!questionIds.length||questionIds.length>20||new Set(questionIds).size!==questionIds.length||!questionIds.every(i=>bank.questions.some(q=>q.id===i)))return null;
 return {operationId,mode:config.mode,bankVersion:bank.version,context,questionIds};
}
export function hasRevisionNote(response){return typeof response?.note==="string"&&response.note.trim().length>0;}
export function savedRevisionNotes(session){
 const questions=Array.isArray(session?.questions)?session.questions:[];
 return questions.flatMap((question,index)=>hasRevisionNote(questionResponse(session,question.id))?[{question,index}]:[]);
}
export function revisionNoteCount(session){
 if(Array.isArray(session?.responses)&&Array.isArray(session?.questionIds)){
  return session.questionIds.filter(id=>hasRevisionNote(questionResponse(session,id))).length;
 }
 const count=session?.summary?.savedNoteCount;
 return Number.isSafeInteger(count)&&count>=0&&count<=(session?.summary?.total??session?.questionIds?.length??20)?count:null;
}
export function sessionSummary(session){
 const summary=session?.summary||{},total=Number.isSafeInteger(summary.total)?summary.total:session?.questionIds?.length||0;
 return {total,answered:summary.answered||0,skipped:summary.skipped||0,unanswered:summary.unanswered??Math.max(0,total-(summary.answered||0)-(summary.skipped||0)),objectiveAnswered:summary.objectiveAnswered||0,objectiveCorrect:summary.objectiveCorrect??null,writtenAnswered:summary.writtenAnswered||0,selfReviewed:summary.selfReviewed||0,savedNoteCount:revisionNoteCount(session)};
}
export function practicedStats(sessions){
 const list=Array.isArray(sessions)?sessions:[];
 return {questions:list.reduce((n,s)=>n+sessionSummary(s).answered,0),sessions:list.length,simulations:list.filter(s=>s.status==="COMPLETED"&&s.mode==="SIMULATION").length};
}
export function upcomingInterviewRounds(rows,today){
 const out=[];
 for(const a of Array.isArray(rows)?rows:[]){if(a.archived)continue;for(const r of Array.isArray(a.rounds)?a.rounds:[])if(typeof r.date==="string"&&r.date>=today&&["SCHEDULED","RESCHEDULED","IN_PROGRESS"].includes(r.status)&&["TECHNICAL","HR","MANAGERIAL","TECHNICAL_INTERVIEW","MANAGERIAL_INTERVIEW","HR_INTERVIEW","BEHAVIORAL_INTERVIEW","FINAL_INTERVIEW"].includes(r.type))out.push({application:a,round:r});}
 return out.sort((a,b)=>a.round.date.localeCompare(b.round.date)||String(a.application.id).localeCompare(String(b.application.id)));
}
export function questionResponse(session,id){return session?.responses?.find(r=>r.questionId===id)||{questionId:id,state:"UNANSWERED",answer:"",selectedOption:null,objectiveResult:null,selfReview:null,bookmarked:false,note:""};}
function summarize(session){const responses=session.responses,answered=responses.filter(r=>r.state==="ANSWERED"),objective=answered.filter(r=>session.questions.find(q=>q.id===r.questionId)?.kind==="OBJECTIVE"),evaluated=objective.filter(r=>r.objectiveResult==="CORRECT"||r.objectiveResult==="INCORRECT");return {total:responses.length,answered:answered.length,skipped:responses.filter(r=>r.state==="SKIPPED").length,unanswered:responses.filter(r=>r.state==="UNANSWERED").length,objectiveAnswered:objective.length,objectiveCorrect:session.mode==="SIMULATION"&&session.status!=="COMPLETED"?null:evaluated.length===objective.length?evaluated.filter(r=>r.objectiveResult==="CORRECT").length:null,writtenAnswered:answered.length-objective.length,selfReviewed:answered.filter(r=>r.selfReview).length,savedNoteCount:responses.filter(hasRevisionNote).length};}
export function makeVolatilePractice(bank,payload){
 const now=new Date().toISOString(),questions=payload.questionIds.map(id=>bank.questions.find(q=>q.id===id));
 const session={id:"browser-"+payload.operationId,revision:1,mode:payload.mode,status:"IN_PROGRESS",context:payload.context,bankVersion:bank.version,createdAt:now,updatedAt:now,completedAt:null,questionIds:payload.questionIds,currentIndex:0,questions,responses:questions.map(q=>questionResponse(null,q.id)),canContinue:false,browserOnly:true};
 return {...session,summary:summarize(session)};
}
export function volatileAction(session,input,grade){
 if(session.revision!==input.expectedRevision)return session;
 let next={...session,revision:session.revision+1,updatedAt:new Date().toISOString(),responses:session.responses.map(r=>({...r}))},q=next.questions[next.currentIndex],r=next.responses.find(r=>r.questionId===input.questionId);
 if(input.action==="ANSWER"&&session.status==="IN_PROGRESS"&&q?.id===input.questionId&&r){r.state="ANSWERED";r.answer=input.answer||"";r.selectedOption=input.selectedOption||null;r.objectiveResult=q.kind==="OBJECTIVE"?grade?.(q,r.selectedOption)||"NOT_SCORED":"NOT_SCORED";r.selfReview=null;}
 else if(input.action==="SKIP"&&session.status==="IN_PROGRESS"&&q?.id===input.questionId&&r?.state==="UNANSWERED"){
  r.state="SKIPPED";r.answer="";r.selectedOption=null;r.objectiveResult=null;r.selfReview=null;
  const ids=next.questionIds,n=ids.length;
  let target=-1;
  for(let offset=1;offset<n;offset++){const candidate=(next.currentIndex+offset)%n;if(questionResponse(next,ids[candidate]).state==="UNANSWERED"){target=candidate;break;}}
  if(target<0){next.status="COMPLETED";next.completedAt=next.updatedAt;}else next.currentIndex=target;
 }
 else if(input.action==="CONTINUE"&&session.status==="IN_PROGRESS"&&questionResponse(next,q?.id).state!=="UNANSWERED"&&next.currentIndex<next.questions.length-1)next.currentIndex++;
 else if(input.action==="REVISIT"&&session.status==="IN_PROGRESS"&&r)next.currentIndex=next.questionIds.indexOf(r.questionId);
 else if(input.action==="COMPLETE"&&session.status==="IN_PROGRESS"){next.status="COMPLETED";next.completedAt=next.updatedAt;}
 else if(input.action==="BOOKMARK"&&r)r.bookmarked=input.bookmark===true;
 else if(input.action==="NOTE"&&r)r.note=String(input.note||"").trim();
 else if(input.action==="REVIEW"&&r?.state==="ANSWERED"&&REVIEW_STATES.includes(input.selfReview)&&next.questions.find(q=>q.id===r.questionId)?.kind==="WRITTEN"&&(session.mode==="GUIDED"||session.status==="COMPLETED"))r.selfReview=input.selfReview;
 else return session;
 next.canContinue=next.status==="IN_PROGRESS"&&questionResponse(next,next.questions[next.currentIndex]?.id).state!=="UNANSWERED";
 next.summary=summarize(next);return next;
}
