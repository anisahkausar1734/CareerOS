import {httpsUrlError} from "./inputValidation.js";
import {safeApplyUrl} from "../components/jobs/opportunityUtils.js";

/** This validates link syntax only; it never resolves or contacts a host. */
export function demoLink(value) {
 if(typeof value!=="string" || !value.trim() || httpsUrlError(value,{label:"Demo link"}))return null;
 return safeApplyUrl(value.trim());
}

export const demoChecks=Object.freeze([
 {id:"workflow",title:"Normal workflow",guide:"In your own authorized test instance, choose one small ordinary workflow. Use fictional input, predict the intended output and compare the result.",options:[["expected","Observed the expected result"],["different","Observed a different result"],["unavailable","Could not complete the check"]]},
 {id:"invalid",title:"Invalid input",guide:"Only where it is safe and expressly permitted, try one ordinary invalid input (for example a missing required field). Check the visible response. Do not probe security, bypass permissions or send requests to public third-party services.",options:[["expected","Observed the intended rejection"],["different","Observed an unexpected result"],["unavailable","Could not safely check"],["not_applicable","Not applicable to this workflow"]]},
 {id:"startup",title:"Reproducible startup",guide:"For your own local project, follow your reviewed setup instructions in a safe test environment. Record whether the project starts as described; do not execute unfamiliar repository commands.",options:[["expected","Started as described"],["different","Startup differed from instructions"],["unavailable","Could not reproduce startup"],["not_applicable","Not applicable to this project"]]},
 {id:"outcome",title:"Actual result and limitation",guide:"Compare a real observed result with the intended behavior. In your own local notes, describe what happened and one known limitation or an untested area. Do not provide data, passwords, logs or screenshots here.",options:[["recorded","Recorded actual result and limitation in my notes"],["partial","Result observed; limitation still to assess"],["unavailable","No result recorded yet"]]}
]);

export function updateDemoResult(results,authorized,id,outcome){
 const check=demoChecks.find(row=>row.id===id);
 if(!authorized||!check)return results;
 if(outcome!==""&&!check.options.some(([code])=>code===outcome))return results;
 const next={...results};
 if(outcome==="")delete next[id];else next[id]=outcome;
 return next;
}
