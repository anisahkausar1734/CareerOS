// Keep only one short-lived draft in memory. Browser history carries an opaque
// marker, never the question. This only fills the local conversation editor.
import {getAccount,subscribeAccount} from "../services/session.js";
import {questionInputError} from "./journeyInputs.js";
const TTL=60000;
let pending=null,timer=null,sequence=0;
function clear(){pending=null;if(timer!==null){clearTimeout(timer);timer=null;}}
subscribeAccount(clear);
export function stageHomeCopilotQuestion(account,question){
 if(!account||getAccount()!==account||questionInputError(question))return null;
 clear();
 const id=String(++sequence);
 pending={id,account,question:question.trim(),expires:Date.now()+TTL};
 timer=setTimeout(clear,TTL);timer?.unref?.();
 return id;
}
export function takeHomeCopilotQuestion(account,id){
 if(pending&&Date.now()>=pending.expires)clear();
 if(!account||getAccount()!==account||pending?.account!==account||pending.id!==id)return "";
 const question=pending.question;clear();return question;
}
