import axios from "axios";
import {API_ORIGIN} from "../config/apiOrigin.js";
import {getAccount,subscribeAccount} from "./session.js";
import {createProfileNameCache} from "../utils/headerIdentity.js";
const cache=createProfileNameCache();
cache.reset(getAccount());
subscribeAccount(()=>cache.reset(getAccount()));
export const subscribeProfileDisplayName=cache.subscribe;
export const getProfileDisplayName=cache.getSnapshot;
export function recordProfileDisplayName(account,profile){return cache.publish(account,profile)}
export function loadProfileDisplayName(account){
 return cache.ensure(account,async email=>(await axios.get(API_ORIGIN+"/api/student-profile/"+encodeURIComponent(email))).data);
}
