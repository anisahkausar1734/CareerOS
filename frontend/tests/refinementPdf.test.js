import test from "node:test";
import assert from "node:assert/strict";
import {pdfSourceError,safeEditableSource,printStyle,editableSourceMessage} from "../src/utils/refinementPdf.js";
const result={status:"READY",text:"Fictional student\nEducation\nTest course",fontFamily:"SERIF",bodySize:12,pages:1,readablePages:1};
test("PDF source checks type, exact magic and 2 MB bounds",async()=>{
 assert.equal(await pdfSourceError(new File(["%PDF-1.4"],"test.pdf",{type:"application/pdf"})),"");
 assert.match(await pdfSourceError(new File(["bad text"],"test.pdf",{type:"application/pdf"})),/header/);
 assert.ok(await pdfSourceError(new File(["%PDF-1.4"],"test.txt",{type:"text/plain"})));
 assert.ok(await pdfSourceError(new File([new Uint8Array(2*1024*1024+1)],"test.pdf",{type:"application/pdf"})));
});
test("validated editable response rejects fabricated partial/ready status and oversize text",()=>{
 assert.equal(safeEditableSource(result).text,result.text);
 assert.equal(safeEditableSource({...result,readablePages:0}),null);
 assert.equal(safeEditableSource({...result,text:"x".repeat(12001)}),null);
 const partial=safeEditableSource({...result,status:"PARTIAL",pages:2,readablePages:1});assert.match(editableSourceMessage(partial),/some pages/);
 assert.equal(safeEditableSource({...result,status:"UNREADABLE",text:""}).text,"");
 assert.equal(safeEditableSource({...result,status:"UNREADABLE"}),null);
});
test("original and reference print rules differ and only whitelist font, size, heading",()=>{
 const original=printStyle("ORIGINAL",safeEditableSource(result).style,null);
 assert.match(original["--refined-font"],/Georgia/);assert.equal(original["--refined-size"],"12pt");
 const reference=printStyle("REFERENCE",null,{fontFamily:"MONO",bodySize:10,heading:"ACCENT"});
 assert.match(reference["--refined-font"],/Courier/);assert.equal(reference["--refined-heading-color"],"#493b87");
 assert.equal(printStyle("REFERENCE",null,{fontFamily:"url(bad)",bodySize:200,heading:"foo"})["--refined-size"],"11pt");
 assert.deepEqual(printStyle("MODERN",null,null),{});
});

import {refinementSourceTemplate,originalTemplateAvailable} from "../src/utils/refinementPdf.js";
test("explicit template survives source selection; original option follows PDF capability, not selected layout",()=>{
 assert.equal(refinementSourceTemplate("CLASSIC_ACADEMIC","review",false),"ORIGINAL");
 assert.equal(refinementSourceTemplate("MODERN","upload",true),"MODERN");
 assert.equal(refinementSourceTemplate("REFERENCE","review",true),"REFERENCE");
 assert.equal(refinementSourceTemplate("ORIGINAL","builder",false,"MODERN"),"MODERN");
 assert.equal(refinementSourceTemplate("ORIGINAL","paste",true),"CLASSIC_ACADEMIC");
 assert.ok(originalTemplateAvailable("review",null,null));
 assert.ok(originalTemplateAvailable("upload",{status:"READY"},{fontFamily:"SERIF"}));
 assert.equal(originalTemplateAvailable("builder",null,null),false);
 assert.equal(originalTemplateAvailable("upload",{status:"UNREADABLE"},null),false);
});
