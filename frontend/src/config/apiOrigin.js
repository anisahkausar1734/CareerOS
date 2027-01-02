// Browser-visible development setting; never place credentials here.
// Production Vite assets are packaged with the Spring Boot API on the SAME origin.
export const normalizeApiOrigin = (value, production = false) =>
  production ? "" : (value?.trim() || "http://localhost:8080").replace(/\/+$/, "");

export const API_ORIGIN = normalizeApiOrigin(import.meta.env?.VITE_API_ORIGIN, Boolean(import.meta.env?.PROD));
export const IS_HOSTED_BUILD = Boolean(import.meta.env?.PROD);

// Runtime capability is deliberately separate from the build/transport boundary.
// Only the exact server release can unlock reviewed private UI functions.
const FULL_FEATURES=new Set(["profile","skill-gap","roadmap","learning","explorer","explorer-saved","copilot","copilot-plans","projects","resume-private","resume-builder","resume-refinement","opportunity-manual","applications","application-resume-association","interview-sessions","professional-records","progress-snapshots","notifications","help-feedback","export","withdraw","provider-github","provider-jsearch","provider-groq","provider-groq-history"]);
let inviteRelease=null;
export function installFullInvite(value,now=Date.now()){
 inviteRelease=null;
 if(!IS_HOSTED_BUILD||value?.enabled!==true||value.release!=="full-invite"||value.privacyVersion!=="full-v1"||typeof value.contact!=="string"||!value.contact||!Array.isArray(value.features)||!Number.isFinite(Date.parse(value.expiresAt))||Date.parse(value.expiresAt)<=now)return null;
 if(value.emailAllowlistedSignup!==undefined&&typeof value.emailAllowlistedSignup!=="boolean")return null;
 inviteRelease=Object.freeze({...value,emailAllowlistedSignup:value.emailAllowlistedSignup===true,features:Object.freeze(value.features.filter(x=>FULL_FEATURES.has(x)))});
 return inviteRelease;
}
export const fullInviteRelease=()=>inviteRelease;
export const clearFullInvite=()=>{inviteRelease=null;};
export const isFullInvite=()=>!!inviteRelease;
export const hostedFeatureUnavailable=feature=>IS_HOSTED_BUILD&&!inviteRelease?.features.includes(feature);
