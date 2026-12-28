// Device-only UI preference. Never records an account, identity or other personal data.
export const THEME_KEY="careeros-theme";
export function normalizeTheme(value){return value==="dark"?"dark":"light"}
export function readTheme(storage){try{return normalizeTheme(storage?.getItem(THEME_KEY))}catch{return "light"}}
export function writeTheme(storage,value){const theme=normalizeTheme(value);try{storage?.setItem(THEME_KEY,theme)}catch{/* device storage may be disabled */}return theme}
let current="light";
const listeners=new Set();
function apply(theme){current=normalizeTheme(theme);if(typeof document!=="undefined"){document.documentElement.dataset.careerTheme=current;const favicon=document.getElementById?.("career-favicon");if(favicon)favicon.setAttribute("href",current==="dark"?"/favicon-dark.svg":"/favicon.svg");}listeners.forEach(listener=>listener());return current}
export const getTheme=()=>current;
export function subscribeTheme(listener){listeners.add(listener);return()=>listeners.delete(listener)}
function deviceStorage(){try{return typeof window==="undefined"?null:window.localStorage}catch{return null}}
export function initializeTheme(){return apply(readTheme(deviceStorage()))}
export function setTheme(theme){return apply(writeTheme(deviceStorage(),theme))}
if(typeof window!=="undefined")window.addEventListener("storage",e=>{if(e.key===THEME_KEY)apply(e.newValue)});
