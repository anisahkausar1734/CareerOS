// Tab-memory numbers keyed by React Router's opaque history entry key, never student data or URLs.
const positions=new Map();
let lastPath=null;
export const safeScroll=n=>typeof n==="number"&&Number.isFinite(n)&&n>=0?n:0;
export function rememberWorkspaceScroll(key,y){
 if(typeof key!=="string"||!key)return;
 positions.delete(key);positions.set(key,safeScroll(y));
 while(positions.size>40)positions.delete(positions.keys().next().value);
}
export function workspaceScrollAction({key,pathname,hash,navigation}){
 const samePath=lastPath===pathname;
 lastPath=pathname;
 if(hash&&hash.length<=200)return {kind:"anchor",hash};
 if(navigation==="POP"&&positions.has(key))return {kind:"position",y:positions.get(key)};
 // Query-only changes (e.g., resource topic focus) keep the document where the feature put it.
 if(samePath&&navigation!=="POP")return {kind:"keep"};
 return {kind:"position",y:0};
}
export function resetWorkspaceScroll(){positions.clear();lastPath=null;}
