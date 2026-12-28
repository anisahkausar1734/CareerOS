// Scope accounting is not an evaluation of project quality. Never invent a
// percentage for legacy, incomplete or inconsistent archived inventories.
const bound=5000;
const exact=value=>Number.isInteger(value)&&value>=0&&value<=bound;
const outside=Object.freeze([
 ["skippedDependencyVendor","Dependency/vendor paths"],
 ["skippedExcluded","Excluded supported-language paths (e.g. sensitive/config/generated)"],
 ["skippedUnsupported","Unsupported or non-source files"]
]);
const skipped=Object.freeze([
 ["skippedEmpty","Empty files"],
 ["skippedOversize","Files beyond size limit"],
 ["skippedDuplicate","Duplicate content (not counted twice)"],
 ["skippedCap","Files beyond review cap"],
 ["skippedMissing","Expected paths missing from archive"],
 ["skippedUnavailable","Unavailable or failed supported inspection"]
]);
export function reviewScope(snapshot){
 if(!snapshot)return {known:false,reason:"No public repository review saved. Scope is not assessed; a local or manual project is welcome."};
 const archive=snapshot?.archiveCoverage, raw=archive?.scopeCoverage;
 if(!raw||typeof raw!=="object")return {known:false,reason:"Exact repository scope was not recorded in this saved review. Explicitly re-review when useful; no additional request is made automatically."};
 const keys=["totalRegularFiles","candidateSourceFiles","inspectedUniqueFiles",...outside.map(([k])=>k),...skipped.map(([k])=>k)];
 if(snapshot?.treeStatus!=="COMPLETE"||!keys.every(k=>exact(raw[k])))return {known:false,reason:"The pinned inventory or inspection accounting is incomplete. No source-coverage percentage can be established."};
 const total=raw.totalRegularFiles,candidates=raw.candidateSourceFiles,inspected=raw.inspectedUniqueFiles;
 const sum=(fields)=>fields.reduce((n,[k])=>n+raw[k],0);
 const impl=snapshot?.sourceImplementationCount,tests=snapshot?.sourceTestCount;
 if(candidates+sum(outside)!==total||inspected+sum(skipped)!==candidates||
    (exact(archive?.eligibleCandidates)&&archive.eligibleCandidates!==candidates)||
    !exact(impl)||!exact(tests)||impl+tests!==inspected||
    !exact(archive?.meaningfulImplementation)||archive.meaningfulImplementation>impl||
    !exact(archive?.meaningfulTests)||archive.meaningfulTests>tests)
  return {known:false,reason:"Saved scope counts are inconsistent. Coverage is not assessed until a fresh consistent review is available."};
 const rows=fields=>fields.map(([key,label])=>({key,label,count:raw[key]}));
 return {known:true,total,candidates,inspected,percent:candidates?Math.round(1000*inspected/candidates)/10:null,wholePercent:total?Math.round(1000*inspected/total)/10:null,
   implementation:impl,tests,meaningfulImplementation:archive.meaningfulImplementation,meaningfulTests:archive.meaningfulTests,
   outside:rows(outside),skipped:rows(skipped)};
}
export function reviewScopeLines(snapshot){
 const scope=reviewScope(snapshot);
 if(!scope.known)return ["Repository review scope: "+scope.reason];
 return [
  "Repository regular files: "+scope.total+"; eligible source paths: "+scope.candidates+"; inspected unique source paths: "+scope.inspected+".",
  scope.percent==null?"No eligible supported source paths; source coverage percent is not applicable.":"Eligible source path coverage: "+scope.percent+"% (scope only, not a quality grade).",
  scope.wholePercent==null?"No regular file denominator for all-repository coverage.":"Inspected unique source paths compared with all regular repository files: "+scope.wholePercent+"% (all files include non-source and vendor content).",
  "Reviewed implementation files: "+scope.implementation+"; reviewed test files: "+scope.tests+"; files containing recognized implementation/model/validation cues: "+scope.meaningfulImplementation+"; files containing recognized test cues: "+scope.meaningfulTests+".",
  "Outside source eligibility: "+scope.outside.map(x=>x.label+": "+x.count).join("; ")+".",
  "Eligible but not independently inspected: "+scope.skipped.map(x=>x.label+": "+x.count).join("; ")+".",
  "README and selected manifest inspection are separate. File paths, counts and coverage do not establish functionality, complexity, safety or code quality."
 ];
}
