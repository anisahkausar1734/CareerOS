// Per browser tab, in-memory layout numbers only. No account data or persistent storage.
let position={x:0,y:0};
const valid=n=>typeof n==="number"&&Number.isFinite(n)&&n>=0?n:0;
export function clampScroll(value,extent,viewport){return Math.min(valid(value),Math.max(0,valid(extent)-valid(viewport)))}
export function rememberSidebarScroll(element){
 if(!element||element.clientWidth<=0||element.clientHeight<=0)return;
 if(element.scrollWidth>element.clientWidth)position.x=clampScroll(element.scrollLeft,element.scrollWidth,element.clientWidth);
 if(element.scrollHeight>element.clientHeight)position.y=clampScroll(element.scrollTop,element.scrollHeight,element.clientHeight);
}
export function restoreSidebarScroll(element){
 if(!element||element.clientWidth<=0||element.clientHeight<=0)return;
 // A mobile horizontal list does not reset the saved desktop vertical position or vice versa.
 if(element.scrollWidth>element.clientWidth)element.scrollLeft=clampScroll(position.x,element.scrollWidth,element.clientWidth);
 if(element.scrollHeight>element.clientHeight)element.scrollTop=clampScroll(position.y,element.scrollHeight,element.clientHeight);
}
export function resetSidebarScroll(){position={x:0,y:0};}
