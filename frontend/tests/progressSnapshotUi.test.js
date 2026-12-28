import test from "node:test";
import assert from "node:assert/strict";
import {validProgressObservation,validProgressSnapshot,SNAPSHOT_METRIC_LABELS,metricLabelValue,progressSnapshotError} from "../src/utils/progressSnapshotUi.js";
const context={academicStage:"Third year",roleStatus:"SUPPORTED",recognizedRole:"Backend Engineer",goal:"FIND_INTERNSHIP",purpose:"GENERAL",rubricVersion:"role-rubric-v1"};
const observation={observedAt:"2026-12-27T10:00:00Z",definitionVersion:"career-progress-v1",context,comparisonKey:"a".repeat(64),roadmapKey:null,metrics:Object.fromEntries(Object.keys(SNAPSHOT_METRIC_LABELS).map(k=>[k,null]))};
test("server observation has exact distinct metric definitions, nullable unknown and correct scope",()=>{
 assert.ok(validProgressObservation(observation));
 assert.ok(validProgressSnapshot({id:"f01a0265-8d2c-4bbd-96b4-bf02d7ac1abb",revision:1,observation}));
 assert.equal(validProgressObservation({...observation,metrics:{...observation.metrics,rawNotes:"private"}}),false);
 assert.equal(validProgressObservation({...observation,context:{...context,purpose:"UNKNOWN"}}),false);
 assert.equal(validProgressObservation({...observation,metrics:{...observation.metrics,recordedSkills:-1}}),false);
 assert.equal(metricLabelValue({value:0,total:0}),"0 / 0");
 assert.equal(metricLabelValue({value:null,total:10}),"Not assessed");
 assert.doesNotMatch(progressSnapshotError({response:{status:409,data:{message:"private content"}}}),/private content/);
});
