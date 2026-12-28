// Only opaque browser entry indices and keys reached inside the signed-in
// workspace. No URLs, profile data, or persistent browser storage.
const entries=new Map();
let collapsed=false;
export function recordWorkspaceEntry({index,key,navigation}){
 if(!Number.isInteger(index)||index<0||typeof key!=="string"||!key)return;
 if(navigation==="PUSH"){for(const n of entries.keys())if(n>=index)entries.delete(n);}
 // A POP to an unfamiliar entry cannot prove the recorded neighbors still
 // belong to this app's current history branch (e.g. a different document).
 if(navigation==="POP"&&entries.has(index)&&entries.get(index)!==key)entries.clear();
 entries.set(index,key);
 while(entries.size>80)entries.delete(entries.keys().next().value);
}
export function forgetWorkspaceEntry(index){if(Number.isInteger(index))entries.delete(index);}
export function canGoWorkspaceBack(index,key){
 return Number.isInteger(index)&&index>0&&entries.get(index)===key&&entries.has(index-1);
}
export function desktopSidebarExpanded(){return !collapsed;}
export function rememberDesktopSidebar(expanded){collapsed=!expanded;}
export function resetWorkspaceHistory(){entries.clear();collapsed=false;}
