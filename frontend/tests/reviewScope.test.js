import test from "node:test";
import assert from "node:assert/strict";
import {reviewScope,reviewScopeLines} from "../src/utils/reviewScope.js";
import {reviewDownload} from "../src/utils/projectIntelligence.js";

const counts={totalRegularFiles:100,candidateSourceFiles:20,inspectedUniqueFiles:14,
 skippedDependencyVendor:40,skippedExcluded:10,skippedUnsupported:30,
 skippedEmpty:1,skippedOversize:1,skippedDuplicate:1,skippedCap:1,skippedMissing:1,skippedUnavailable:1};
const snapshot={treeStatus:"COMPLETE",sourceStatus:"ARCHIVE_PARTIAL",sourceCandidates:20,sourceImplementationCount:10,sourceTestCount:4,
 archiveCoverage:{commitSha:"a".repeat(40),eligibleCandidates:20,meaningfulImplementation:6,meaningfulTests:2,scopeCoverage:counts}};
test("exact regular files and eligible unique source inspection are separated from merit",()=>{
 const scope=reviewScope(snapshot);assert.equal(scope.known,true);assert.equal(scope.total,100);assert.equal(scope.candidates,20);
 assert.equal(scope.inspected,14);assert.equal(scope.percent,70);assert.equal(scope.wholePercent,14);assert.equal(scope.meaningfulImplementation,6);assert.equal(scope.meaningfulTests,2);
 assert.equal(scope.outside.reduce((n,x)=>n+x.count,0),80);
 assert.equal(scope.skipped.reduce((n,x)=>n+x.count,0),6);
 assert.match(reviewScopeLines(snapshot).join(" "),/70% \(scope only, not a quality grade\)/);
 const report=reviewDownload({projectName:"Fictional project",status:"COMPLETED",publicEvidence:snapshot},null);
 assert.match(report,/Repository regular files: 100; eligible source paths: 20; inspected unique source paths: 14/);
 assert.match(report,/Overall project rating unavailable/);
 assert.doesNotMatch(report,/\d+\/100/);
});
test("legacy, incomplete or inconsistent inventory never manufactures a percentage",()=>{
 const bare={...snapshot,archiveCoverage:{...snapshot.archiveCoverage,scopeCoverage:undefined}};
 assert.equal(reviewScope(bare).known,false);
 assert.match(reviewScopeLines(bare)[0],/not recorded/);
 assert.equal(reviewScope({...snapshot,treeStatus:"PARTIAL"}).known,false);
 for(const changed of [{totalRegularFiles:null},{candidateSourceFiles:21},{skippedUnavailable:-1},{skippedCap:2},{skippedExcluded:8},{inspectedUniqueFiles:15},{totalRegularFiles:5001},{skippedMissing:1.5}]){
  assert.equal(reviewScope({...snapshot,archiveCoverage:{...snapshot.archiveCoverage,scopeCoverage:{...counts,...changed}}}).known,false);
 }
 assert.equal(reviewScope({...snapshot,sourceTestCount:5}).known,false);
 assert.equal(reviewScope({...snapshot,archiveCoverage:{...snapshot.archiveCoverage,meaningfulTests:500}}).known,false);
});
test("zero eligible sources and complete failed archive do not claim project failure",()=>{
 const raw={...counts,totalRegularFiles:1,candidateSourceFiles:0,inspectedUniqueFiles:0,skippedDependencyVendor:0,skippedExcluded:0,skippedUnsupported:1,
  skippedEmpty:0,skippedOversize:0,skippedDuplicate:0,skippedCap:0,skippedMissing:0,skippedUnavailable:0};
 const noSource={...snapshot,sourceStatus:"NO_SUPPORTED_SOURCE",sourceImplementationCount:0,sourceTestCount:0,
  archiveCoverage:{...snapshot.archiveCoverage,eligibleCandidates:0,meaningfulImplementation:0,meaningfulTests:0,scopeCoverage:raw}};
 assert.equal(reviewScope(noSource).known,true);assert.equal(reviewScope(noSource).percent,null);
 const failed={...snapshot,sourceStatus:"ARCHIVE_UNAVAILABLE",sourceImplementationCount:0,sourceTestCount:0,
  archiveCoverage:{...snapshot.archiveCoverage,meaningfulImplementation:0,meaningfulTests:0,scopeCoverage:{...counts,inspectedUniqueFiles:0,
   skippedEmpty:0,skippedOversize:0,skippedDuplicate:0,skippedCap:0,skippedMissing:0,skippedUnavailable:20}}};
 assert.equal(reviewScope(failed).known,true);assert.equal(reviewScope(failed).percent,0);
 assert.match(reviewScopeLines(failed).join(" "),/20\./);
});
