import test from "node:test";
import assert from "node:assert/strict";
import {readFileSync} from "node:fs";
const src=p=>readFileSync(new URL("../src/components/copilot/"+p,import.meta.url),"utf8");
test("optional AI status is concise; data controls and retention semantics are accessible in native disclosure",()=>{
 const source=src("ExternalAiCopilot.jsx"),start=source.indexOf("function DataUseDetails("),end=source.indexOf("function Preview(",start);
 const details=source.slice(start,end);
 assert.match(details,/<details[^>]*><summary[^>]*>How your data is used<\/summary>/);
 assert.doesNotMatch(details,/<details[^>]*\bopen\b/);
 for(const needle of ["Provider data controls","Server retention rules","operator configuration","cannot undo earlier external processing","Deleting a conversation","not complete chat transcripts","provider retention or quota usage"])assert.ok(details.includes(needle),needle);
 assert.match(source,/Use local Copilot or review saved responses below/);
 assert.match(source,/No saved responses yet/);
 assert.match(source,/<DataUseDetails retainedLimit=\{status\?\.retainedLimit\}/);
 const conversation=src("AiConversationThreads.jsx");
 assert.match(conversation,/Load saved conversations/);
 assert.match(conversation,/!loaded\?null:!threads.length/);
 assert.doesNotMatch(conversation,/Load your saved conversations to create or edit them/);
});
test("exact fresh preview and adult/per-request consent stay visible and independent of optional explanation",()=>{
 const source=src("ExternalAiCopilot.jsx"),start=source.indexOf("function Preview("),end=source.indexOf("function ExternalWorkspace(",start);
 const preview=source.slice(start,end);
 assert.match(preview,/<details className="copilot-ai-panel" open>/);
 for(const needle of ["Exact system instruction","Exact user payload","United States","at least 18 years old","for this request only","No automatic paid fallback"])assert.ok(preview.includes(needle),needle);
 assert.match(preview,/disabled=\{busy\|\|!adult\|\|!consent\}/);
 assert.match(source,/onClick=\{onGenerate\}/);
 assert.match(source,/Delete this saved AI result from CareerOS\? This cannot undo any earlier external processing, provider retention or quota usage/);
 assert.match(source,/Unavailable in closed hosted pilot/);
 assert.match(source,/External AI and private saved AI responses are disabled in this synthetic pilot/);
});
