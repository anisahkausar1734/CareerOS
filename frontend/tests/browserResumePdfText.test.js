import test from "node:test";
import assert from "node:assert/strict";
import {collectBrowserPdfText} from "../src/utils/browserResumePdfText.js";
const item=(str,hasEOL=false,x=0,y=10,width=18)=>({str,hasEOL,transform:[12,0,0,12,x,y],width,height:12});
const doc=pages=>({numPages:pages.length,async getPage(index){return {streamTextContent(){return new ReadableStream({start(c){for(const chunk of pages[index-1])c.enqueue({items:chunk});c.close();}})},cleanup(){}};}});
test("bounded local extraction retains exact text and approximates explicit EOL and visible line breaks",async()=>{
 const pdf=doc([[[item("Fictional",false,0,30,35),item("Student",true,41,30,28)],[item("Education",false,0,18,40),item("B.Tech",true,0,6,25)]]]);
 const result=await collectBrowserPdfText(pdf);
 assert.equal(result.status,"READY");assert.equal(result.text,"Fictional Student\nEducation\nB.Tech");assert.equal(result.pages,1);assert.equal(result.readablePages,1);
});
test("page limit, scan, partial, oversized, unsupported text and cancellation remain honest",async()=>{
 await assert.rejects(collectBrowserPdfText(doc(Array(11).fill([]))),/PAGE_LIMIT/);
 assert.equal((await collectBrowserPdfText(doc([[]]))).status,"UNREADABLE");
 const partial=await collectBrowserPdfText(doc([[[item("Fictional",true)]],[]]));assert.deepEqual([partial.status,partial.readablePages,partial.text],["PARTIAL",1,"Fictional"]);
 const oversized=await collectBrowserPdfText(doc([[[item("X".repeat(12001))]]]));assert.equal(oversized.status,"TOO_LONG");assert.equal(oversized.text,"");
 const garbled=await collectBrowserPdfText(doc([[[item("Fictional\uFFFD")]]]));assert.equal(garbled.status,"UNSUPPORTED_TEXT");assert.equal(garbled.text,"");
 const abort=new AbortController();abort.abort();await assert.rejects(collectBrowserPdfText(doc([[]]),abort.signal),/CANCELLED/);
});
