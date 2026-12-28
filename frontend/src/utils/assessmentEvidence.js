// Actual completed authored practice only. Never infer skill mastery or
// combine distinct question difficulties, sessions or unscored responses.
import {INTERVIEW_BANK_VERSION,authoritativePracticeQuestions} from "./interviewPreparation.js";
import {resolvePracticeRole} from "./interviewBank.js";
const UUID=/^[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/;
const validCount=(n,max=20)=>Number.isSafeInteger(n)&&n>=0&&n<=max;
const roleKey=value=>typeof value==="string"?(resolvePracticeRole(value)?.label||value).trim().toLowerCase():"";
const boundedLabel=(value,max)=>typeof value==="string"?value.trim().slice(0,max):"";
const byId=new Map(authoritativePracticeQuestions.map(q=>[q.id,q]));
export const validPracticeSessionId=id=>typeof id==="string"&&UUID.test(id);
export function completedPracticeLink(id){return validPracticeSessionId(id)?"/interview-prep?session="+encodeURIComponent(id):null;}
export function ownedCompletedSession(search,history){
 const params=new URLSearchParams(search),id=params.get("session");
 if(!params.has("session"))return {requested:false,id:null};
 if(params.getAll("session").length!==1||!validPracticeSessionId(id)||!Array.isArray(history))return {requested:true,id:null};
 return {requested:true,id:history.some(s=>s?.id===id&&s.status==="COMPLETED")?id:null};
}
export function completedPracticeEvidence(history,currentRole=""){
 if(!Array.isArray(history))return null;
 const selected=roleKey(currentRole),seen=new Set(),out=[];
 for(const s of history.slice(0,12)){
  if(!validPracticeSessionId(s?.id)||seen.has(s.id)||s.status!=="COMPLETED")continue;
  seen.add(s.id);
  const role=boundedLabel(s.context?.role,120),key=roleKey(role);
  if(selected&&key&&key!==selected)continue;
  const summary=s.summary||{},total=validCount(summary.total)&&summary.total>0?summary.total:null;
  const objectiveAnswered=total!==null&&validCount(summary.objectiveAnswered,total)?summary.objectiveAnswered:null;
  const correct=objectiveAnswered!==null&&s.bankVersion===INTERVIEW_BANK_VERSION&&validCount(summary.objectiveCorrect,objectiveAnswered)?summary.objectiveCorrect:null;
  const written=total!==null&&validCount(summary.writtenAnswered,total)?summary.writtenAnswered:null;
  const reviewed=written!==null&&validCount(summary.selfReviewed,written)?summary.selfReviewed:null;
  out.push({id:s.id,path:completedPracticeLink(s.id),role:role||null,scope:selected&&key===selected?"CURRENT_ROLE":key?"RECORDED_ROLE":"GENERAL",level:boundedLabel(s.context?.level,40)||null,mode:s.mode==="SIMULATION"?"Simulation":s.mode==="GUIDED"?"Guided practice":"Mode not recorded",total,objectiveAnswered,objectiveCorrect:correct,writtenAnswered:written,writtenSelfReviewed:reviewed,bankVersion:boundedLabel(s.bankVersion,64)||null});
 }
 return out;
}
export function practiceTopicEvidence(session){
 if(session?.status!=="COMPLETED"||session.bankVersion!==INTERVIEW_BANK_VERSION||!Array.isArray(session.questions)||!Array.isArray(session.responses)||session.questions.length>20)return null;
 const ids=new Set(),responseById=new Map(),rows=new Map();
 for(const r of session.responses){if(!r||typeof r.questionId!=="string"||responseById.has(r.questionId))return null;responseById.set(r.questionId,r);}
 let unavailable=0;
 for(const q of session.questions){
  if(!q||ids.has(q.id))return null;ids.add(q.id);
  const known=byId.get(q.id),r=responseById.get(q.id);
  if(!known||known.kind!=="OBJECTIVE"&&q.kind!=="WRITTEN"||known.kind==="OBJECTIVE"&&q.kind!=="OBJECTIVE"||known.question!==q.prompt||known.topic!==q.topic||known.category!==q.category||known.level!==q.level||!r){unavailable++;continue;}
  const key=JSON.stringify([q.category,q.topic,q.level]),row=rows.get(key)||{category:q.category,topic:q.topic,level:q.level,objectiveTotal:0,assessed:0,correct:0,notScored:0,writtenAnswered:0,writtenSelfReviewed:0};
  if(q.kind==="OBJECTIVE"){
   row.objectiveTotal++;
   // Preserve server-recorded outcomes, without guessing from the selected option or treating skips as wrong.
   if(r.state==="ANSWERED"&&Array.isArray(q.options)&&known.options?.some(o=>o.id===r.selectedOption)&&JSON.stringify(q.options)===JSON.stringify(known.options)&&["CORRECT","INCORRECT"].includes(r.objectiveResult)){row.assessed++;if(r.objectiveResult==="CORRECT")row.correct++;}
   else row.notScored++;
  }else if(r.state==="ANSWERED"){row.writtenAnswered++;if(["NEEDS_PRACTICE","OK","CONFIDENT"].includes(r.selfReview))row.writtenSelfReviewed++;}
  rows.set(key,row);
 }
 return {rows:[...rows.values()].filter(r=>r.objectiveTotal||r.writtenAnswered),unavailable};
}
