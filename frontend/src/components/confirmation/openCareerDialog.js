import {confirmationOptions,onceDecision} from "./dialogContract.js";
import {getAccount,subscribeAccount} from "../../services/session.js";
import "./careerConfirmation.css";

let active=null;
let sequence=0;

function element(tag,klass,text){
 const node=document.createElement(tag);
 if(klass)node.className=klass;
 if(text)node.textContent=text;
 return node;
}

/**
 * Browser modal, not a window.confirm. Native dialog provides top-layer/inert behavior.
 * Fail closed on unsupported DOM, parallel request, navigation, replacement account or cleanup.
 */
export function openCareerDialog(input,{signal}={}){
 if(typeof document==="undefined"||signal?.aborted||active)return Promise.resolve(false);
 const options=confirmationOptions(input);
 const account=getAccount();
 const href=typeof location==="undefined"?"":location.href;
 const dialog=element("dialog","career-confirmation");
 if(typeof dialog.showModal!=="function")return Promise.resolve(false);
 const trigger=document.activeElement;
 const uid="career-confirm-"+(++sequence);
 dialog.setAttribute("role",options.notice?"dialog":"alertdialog");
 dialog.setAttribute("aria-modal","true");
 dialog.setAttribute("aria-labelledby",uid+"-title");
 if(options.message)dialog.setAttribute("aria-describedby",uid+"-message");
 if(options.danger)dialog.dataset.danger="true";
 const panel=element("div","career-confirmation-panel");
 const icon=element("span","career-confirmation-icon",options.danger?"!":options.notice?"i":"?");
 icon.setAttribute("aria-hidden","true");
 const copy=element("div","career-confirmation-copy");
 const title=element("h2","career-confirmation-title",options.title);title.id=uid+"-title";
 copy.append(title);
 if(options.message){const message=element("p","career-confirmation-message",options.message);message.id=uid+"-message";copy.append(message);}
 if(options.details){
  const details=element("details","career-confirmation-details");
  details.append(element("summary","","What else should I know?"),element("p","",options.details));
  copy.append(details);
 }
 const heading=element("div","career-confirmation-head");heading.append(icon,copy);panel.append(heading);
 const actions=element("div","career-confirmation-actions");
 const cancel=element("button","career-confirmation-button career-confirmation-cancel","Cancel");
 const approve=element("button","career-confirmation-button career-confirmation-approve",options.notice?"OK":options.confirmLabel);
 cancel.type="button";approve.type="button";
 if(!options.notice)actions.append(cancel);
 actions.append(approve);panel.append(actions);dialog.append(panel);
 const initial=options.notice?approve:cancel;
 initial.setAttribute("autofocus","");
 return new Promise(resolve=>{
  let unsubscribe=()=>{};
  const finish=onceDecision(resolve,requested=>{
   const allowed=requested&&!signal?.aborted&&getAccount()===account&&(typeof location==="undefined"||location.href===href);
   if(active===finish)active=null;
   try{signal?.removeEventListener("abort",onAbort);window.removeEventListener("popstate",onAbort);window.removeEventListener("pagehide",onAbort);unsubscribe();}catch{/* Best-effort listener cleanup must not prevent cancellation. */}
   try{if(dialog.open)dialog.close();}catch{/* Removal below still closes an unavailable dialog. */}
   dialog.remove();
   if(trigger?.isConnected&&typeof trigger.focus==="function")try{trigger.focus({preventScroll:true});}catch{/* Focus may be unavailable after navigation. */}
   return allowed;
  });
  function onAbort(){finish(false);}
  active=finish;
  cancel.addEventListener("click",onAbort);
  approve.addEventListener("click",()=>finish(true));
  dialog.addEventListener("cancel",event=>{event.preventDefault();onAbort();});
  dialog.addEventListener("close",onAbort);
  // Never let an outside click on the backdrop grant consent. Native modal keeps it inert.
  dialog.addEventListener("keydown",event=>{
   if(event.key!=="Tab")return;
   const buttons=[...dialog.querySelectorAll("summary,button")].filter(x=>!x.disabled&&x.getClientRects().length);
   if(buttons.length===0)return;
   const first=buttons[0],last=buttons.at(-1);
   if(event.shiftKey&&document.activeElement===first){event.preventDefault();last.focus();}
   else if(!event.shiftKey&&document.activeElement===last){event.preventDefault();first.focus();}
  });
  signal?.addEventListener("abort",onAbort,{once:true});
  window.addEventListener("popstate",onAbort);
  window.addEventListener("pagehide",onAbort);
  unsubscribe=subscribeAccount(()=>{if(getAccount()!==account)onAbort();});
  if(signal?.aborted){finish(false);return;}
  try{document.body.append(dialog);dialog.showModal();initial.focus({preventScroll:true});}catch{finish(false);}
 });
}
