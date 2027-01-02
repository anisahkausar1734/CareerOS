import test from "node:test";
import assert from "node:assert/strict";
import {customContextLabels,unclassifiedRequirementInfo} from "../src/utils/refinementInputQuality.js";
import {requirementReview,opportunityContext,eligibilityReview} from "../src/utils/refinementOpportunity.js";
import {proposals,textRequirementComparison} from "../src/utils/refinementWorkflow.js";
import {createTypographySampler,collectPdfTypography} from "../src/utils/pdfTypography.js";
import {referenceImageDimensions} from "../src/utils/refinementReference.js";
import {printStyle} from "../src/utils/refinementPdf.js";
test("unrecognized custom titles and companies require acknowledgement; recognized labels and short acronyms are not blocked",()=>{
 assert.deepEqual(customContextLabels("dsds","sdasd"),{role:true,company:true});
 assert.deepEqual(customContextLabels("Backend Engineer","Google"),{role:false,company:false});
 assert.deepEqual(customContextLabels("","TCS"),{role:false,company:false});
 assert.deepEqual(customContextLabels("RTL intern","X"),{role:true,company:true});
});
test("unclassified lines remain reviewable but cannot count as requirements or create evidence cues",()=>{
 const input={jd:"scscszc\nPython"};
 assert.equal(requirementReview(input).rows.length,2);assert.equal(unclassifiedRequirementInfo(requirementReview(input).rows).only,true);
 assert.deepEqual(opportunityContext(input).classified,[]);
 const result=textRequirementComparison(input,"Python","Python",null,null);assert.equal(result.current.total,0);assert.deepEqual(result.rows,[]);
 const edited={...input,requirementEdits:{"listing-1":{kind:"required"}}};
 assert.equal(unclassifiedRequirementInfo(requirementReview(edited).rows).only,false);assert.equal(textRequirementComparison(edited,"Python","Python",null,null).current.found,1);
 assert.notEqual(unclassifiedRequirementInfo(requirementReview(input).rows).stamp,unclassifiedRequirementInfo(requirementReview({...input,jd:"changed"}).rows).stamp);
 const possible={jd:"Bachelor's degree or equivalent"};assert.equal(eligibilityReview(possible,"",null,false).status,"UNKNOWN");
 assert.equal(eligibilityReview({...possible,ignoreUnclassified:true},"",null,false).rows.length,0);
});
test("bare gibberish candidate notes do not become factual proposals",()=>{
 const items=proposals("Student\nSkills\nPython",{notes:"scscszc",candidateDocument:"sdasd"});
 assert.equal(items.filter(item=>item.factual).length,0);
 const real=proposals("Student\nEducation\nB.Tech",{notes:"Skills: Rust"});
 assert.ok(real.some(item=>item.factual&&item.after.includes("Rust")));
});
test("typography sampler returns only bounded approximate style, never reference text; unsupported cues stay unknown",async()=>{
 const sampler=createTypographySampler();
 sampler.chunk({styles:{f1:{fontFamily:"serif"},f2:{fontFamily:"sans-serif"}},items:[{str:"REFERENCE_PRIVATE_TEXT",fontName:"f1",transform:[12,0,0,12,1,1]},{str:"name",fontName:"f2",transform:[20,0,0,20,1,2]}]});
 assert.deepEqual(sampler.result(),{fontFamily:"SERIF",bodySize:12,heading:"LINE"});
 assert.doesNotMatch(JSON.stringify(sampler.result()),/PRIVATE_TEXT/);
 const style=await collectPdfTypography({numPages:1,async getPage(){return {streamTextContent(){return new ReadableStream({start(c){c.enqueue({styles:{f:{fontFamily:"monospace"}},items:[{str:"Reference mock body text",fontName:"f",transform:[10,0,0,10,1,1]}]});c.close();}})}};}},null);
 assert.deepEqual(style,{fontFamily:"MONO",bodySize:10,heading:"LINE"});assert.match(printStyle("REFERENCE",null,style)["--refined-font"],/Courier/);
 assert.throws(()=>sampler.chunk({items:[{str:"x".repeat(48001)}]}),/STYLE_LIMIT/);
});
test("reference images are checked using native dimensions before decode",()=>{
 const png=new Uint8Array(24);const d=new DataView(png.buffer);d.setUint32(8,13);d.setUint32(12,0x49484452);d.setUint32(16,100);d.setUint32(20,200);
 assert.deepEqual(referenceImageDimensions(png,"image/png"),{width:100,height:200});
 const jpg=new Uint8Array([255,216,255,192,0,8,8,0,10,0,20,1]);
 assert.deepEqual(referenceImageDimensions(jpg,"image/jpeg"),{width:20,height:10});
 assert.equal(referenceImageDimensions(new Uint8Array(8),"image/png"),null);
});
