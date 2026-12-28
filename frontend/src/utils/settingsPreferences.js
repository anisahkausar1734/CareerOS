import {AI_LANGUAGES} from "./centralAiUi.js";
export const SETTINGS_SECTIONS=Object.freeze(["appearance","notifications","account","privacy","ai","language"]);
export const AI_LANGUAGE_KEY="careeros-ai-response-language";
export const AI_LANGUAGE_CHOICES=Object.freeze([["ENGLISH","English"],["HINDI","Hindi"],["TELUGU","Telugu"],["MIXED","Mixed language"]].map(Object.freeze));
export function normalizeAiResponseLanguage(v){return AI_LANGUAGES.includes(v)?v:"ENGLISH";}
function storage(){try{return typeof window==="undefined"?null:window.localStorage;}catch{return null;}}
// A device-only enum, not consent, account context, a question or a provider request.
export function readAiResponseLanguage(target=storage()){try{return normalizeAiResponseLanguage(target?.getItem(AI_LANGUAGE_KEY));}catch{return "ENGLISH";}}
export function writeAiResponseLanguage(v,target=storage()){const value=normalizeAiResponseLanguage(v);try{target?.setItem(AI_LANGUAGE_KEY,value);return {value,saved:!!target};}catch{return {value,saved:false};}}
export function settingsSection(value,{legacy=false,hash=""}={}){if(SETTINGS_SECTIONS.includes(value))return value;if(legacy)return /^#(?:privacy|data|export|erase)/i.test(hash)?"privacy":"account";return "appearance";}
