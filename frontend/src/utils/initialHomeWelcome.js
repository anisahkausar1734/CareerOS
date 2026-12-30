// A one-time, owner-bound welcome for the first Home arrival after a successful
// initial profile creation. Never persist it to storage or browser history.
import {getAccount,subscribeAccount} from "../services/session.js";
let pendingOwner=null;
subscribeAccount(()=>{pendingOwner=null;});
export function markInitialHomeWelcome(account){
 if(!account||getAccount()!==account)return false;
 pendingOwner=account;return true;
}
// A pure check allows React to render/initialize twice in development StrictMode.
export function hasInitialHomeWelcome(account){
 return Boolean(account&&getAccount()===account&&pendingOwner===account);
}
export function consumeInitialHomeWelcome(account){
 if(!hasInitialHomeWelcome(account))return false;
 pendingOwner=null;return true;
}
