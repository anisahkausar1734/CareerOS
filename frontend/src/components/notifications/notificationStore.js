import {useSyncExternalStore} from "react";
import axios from "axios";
import {API_ORIGIN,hostedFeatureUnavailable} from "../../config/apiOrigin.js";
import {getAccount,subscribeAccount} from "../../services/session.js";
import {getOpportunitySessionRevision} from "../../utils/opportunityHandoff.js";
import {validNotificationView} from "../../utils/notificationCentre.js";

const endpoint=API_ORIGIN+"/api/notifications/me";
const blank=()=>({view:null,status:hostedFeatureUnavailable("notifications")?"HOSTED":"IDLE",busy:false,error:"",loadedAt:0});
let state=blank(),pending=null,controller=null;
const listeners=new Set();
export const getNotificationState=()=>state;
export const subscribeNotifications=listener=>{listeners.add(listener);return()=>listeners.delete(listener);};
export const useNotificationState=()=>useSyncExternalStore(subscribeNotifications,getNotificationState,getNotificationState);
function send(patch){state={...state,...patch};listeners.forEach(fn=>fn());}
subscribeAccount(()=>{controller?.abort();controller=null;pending=null;state=blank();listeners.forEach(fn=>fn());});
function identity(){return {account:getAccount(),revision:getOpportunitySessionRevision()};}
const active=id=>id.account&&getAccount()===id.account&&getOpportunitySessionRevision()===id.revision;
export function refreshNotifications({force=false}={}){
 if(hostedFeatureUnavailable("notifications")||!getAccount())return Promise.resolve(false);
 if(pending)return pending;
 if(!force&&state.status==="READY"&&Date.now()-state.loadedAt<30000)return Promise.resolve(true);
 const id=identity(),ctl=new AbortController();
 controller=ctl;send({status:"LOADING",error:""});
 const request=axios.get(endpoint,{signal:ctl.signal,timeout:8000}).then(({data})=>{
  if(!active(id)||ctl.signal.aborted)return false;
  const view=validNotificationView(data);
  if(!view)throw Error("Malformed notification view");
  send({view,status:"READY",loadedAt:Date.now(),error:""});return true;
 }).catch(()=>{if(active(id)&&!ctl.signal.aborted)send({view:null,status:"ERROR",loadedAt:0,error:"Notifications could not be loaded. Retry when the service is available."});return false;}).finally(()=>{if(pending===request){pending=null;controller=null;}});
 pending=request;return request;
}
export function updateNotifications(action,ids=[],preferences=null){
 if(hostedFeatureUnavailable("notifications")||!getAccount()||pending||state.busy||state.status!=="READY"||!state.view)return Promise.resolve(false);
 const id=identity(),ctl=new AbortController(),expectedRevision=state.view.revision;
 controller=ctl;send({busy:true,error:""});
 const request=axios.put(endpoint,{expectedRevision,action,ids,preferences},{signal:ctl.signal,timeout:8000}).then(({data})=>{
  if(!active(id)||ctl.signal.aborted)return false;
  const view=validNotificationView(data);
  if(!view||view.revision<expectedRevision)throw Error("Unconfirmed notification change");
  send({view,status:"READY",loadedAt:Date.now(),error:""});return true;
 }).catch(e=>{if(active(id)&&!ctl.signal.aborted)send({view:null,status:"ERROR",loadedAt:0,error:e.response?.status===409?"Notifications changed elsewhere. Refresh before making another change.":"Notification change was not confirmed. Refresh before retrying."});return false;}).finally(()=>{if(pending===request){pending=null;controller=null;if(active(id))send({busy:false});}});
 pending=request;return request;
}
