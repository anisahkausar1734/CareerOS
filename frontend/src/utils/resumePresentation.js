export function displayPercent(value) {
  if(typeof value!=="number"||!Number.isFinite(value)||value<0||value>100)return null;
  return value;
}
export function resumePresentation(data) {
  const list=value=>Array.isArray(value)?value:[];
  const ready=data?.status==="READY";
  if(!ready)return {ready:false,checks:[],found:0,total:0,declaredFound:0,declaredMissing:0,roleFound:0,roleMissing:0,metrics:[]};
  const checks=list(data.checklist);
  const found=checks.filter(c=>c?.found===true).length;
  const observed=(key)=>list(data[key]).length;
  return {
    ready,checks,found,total:checks.length,
    declaredFound:observed("profileMentions"),declaredMissing:observed("profileNotFound"),
    roleFound:observed("roleMentions"),roleMissing:observed("roleNotFound"),
    metrics:[
      {title:"Document checklist",value:displayPercent(data.reviewScore),caption:"Text signals detected"},
      {title:"Role term coverage",value:displayPercent(data.roleCoverage),caption:"Reviewed role terms"},
      {title:"Declared skills",value:displayPercent(data.profileCoverage),caption:"Profile terms in PDF"},
      {title:"ATS score",value:null,caption:"No ATS simulation"},
      {title:"Career readiness",value:null,caption:"No hiring prediction"}
    ]
  };
}
