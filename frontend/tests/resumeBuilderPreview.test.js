import test from "node:test";
import assert from "node:assert/strict";
import {readFileSync} from "node:fs";
test("on-demand builder preview uses native modal, returns focus, and retains closed PDF controls",()=>{
 const src=readFileSync(new URL("../src/pages/ResumeBuilder.jsx",import.meta.url),"utf8"),css=readFileSync(new URL("../src/styles/resumeBuilder.css",import.meta.url),"utf8");
 assert.match(src,/aria-haspopup="dialog" aria-expanded=\{previewOpen\}/);
 assert.match(src,/previewOpen&&<dialog/);assert.match(src,/\.showModal\(\)/);assert.match(src,/onClose=\{closePreview\}/);assert.match(src,/previewDialog.current\?\.close\(\)/);
 assert.match(src,/trigger\?\.isConnected\)trigger.focus\(\)/);assert.match(src,/onKeyDown=\{keepPreviewFocus\}/);assert.match(src,/event.preventDefault\(\);targets\[next\]\.focus\(\)/);
 assert.doesNotMatch(src,/<aside className="career-panel resume-builder-preview"/);
 const exportArea=src.split('aria-label="Review and export Resume"')[1].split("{previewOpen&&<dialog")[0];
 assert.match(exportArea,/Print \/ Save as PDF/);assert.match(exportArea,/Review downloaded PDF/);assert.match(exportArea,/confirmedDraft===JSON.stringify\(draft\)/);
 assert.match(src,/createPortal\(<div className="resume-builder-print"/);assert.match(css,/resume-builder-preview-dialog,\.resume-builder-preview-dialog::backdrop\{display:none!important/);
 assert.match(css,/\.resume-builder-grid\{display:grid;grid-template-columns:minmax\(0,1fr\)/);
});
