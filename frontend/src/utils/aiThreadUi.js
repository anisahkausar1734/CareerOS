import {eligiblePriorAnswer} from './aiFeatureUi.js';
import {validAiResult} from './centralAiUi.js';

export const AI_THREAD_LIMIT=5;
export const AI_THREAD_RESULT_LIMIT=4;
const UUID=/^[a-f0-9]{8}-[a-f0-9]{4}-4[a-f0-9]{3}-[89ab][a-f0-9]{3}-[a-f0-9]{12}$/;
const rev=v=>Number.isSafeInteger(v)&&v>=1&&v<=1_000_000_000;
const stamp=v=>typeof v==='string'&&Number.isFinite(Date.parse(v))&&v.length<=50&&/Z$|[+-]\d{2}:\d{2}$/.test(v);
export function aiThreadNameError(name){
 if(typeof name!=='string'||!name.trim())return 'Enter a private conversation name.';
 if(name.length>80)return 'Use at most 80 characters.';
 if([...name].some(c=>/\p{C}/u.test(c)||/[\r\n\t]/.test(c)))return 'Use a plain, single-line conversation name.';
 return '';
}
export function validAiThreadRef(ref){
 return !!ref&&UUID.test(ref.resultId||'')&&rev(ref.revision);
}
export function validAiThread(thread){
 return !!thread&&UUID.test(thread.id||'')&&rev(thread.revision)&&!aiThreadNameError(thread.name)&&stamp(thread.createdAt)&&stamp(thread.updatedAt)&&Array.isArray(thread.results)&&thread.results.length<=AI_THREAD_RESULT_LIMIT&&thread.results.every(validAiThreadRef)&&new Set(thread.results.map(r=>r.resultId)).size===thread.results.length;
}
export const eligibleThreadAnswer=r=>validAiResult(r)&&r.status==='SUCCEEDED'&&eligiblePriorAnswer(r);
export function exactThreadAnswer(rows,ref){
 return validAiThreadRef(ref)&&Array.isArray(rows)?rows.find(r=>eligibleThreadAnswer(r)&&r.id===ref.resultId&&r.revision===ref.revision)||null:null;
}
export function exactAiThread(threads,rows,id,revision){
 const value=Array.isArray(threads)?threads.find(t=>validAiThread(t)&&t.id===id&&t.revision===revision):null;
 return value&&value.results.length>0&&value.results.every(ref=>exactThreadAnswer(rows,ref))?value:null;
}
export function aiThreadDraftPayload(name,results,rows){
 if(aiThreadNameError(name)||!Array.isArray(results)||results.length>AI_THREAD_RESULT_LIMIT||new Set(results.map(r=>r?.resultId)).size!==results.length||!results.every(ref=>exactThreadAnswer(rows,ref)))return null;
 return {name:name.trim(),results:results.map(({resultId,revision})=>({resultId,revision}))};
}
