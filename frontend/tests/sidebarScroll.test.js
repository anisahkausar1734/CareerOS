import test from "node:test";
import assert from "node:assert/strict";
import {readFileSync} from "node:fs";
import {clampScroll,rememberSidebarScroll,restoreSidebarScroll,resetSidebarScroll} from "../src/utils/sidebarScroll.js";
const desktop=(scrollTop=0)=>({scrollTop,scrollLeft:0,scrollWidth:240,clientWidth:240,scrollHeight:1400,clientHeight:800});
const mobile=(scrollLeft=0)=>({scrollLeft,scrollTop:0,scrollWidth:1600,clientWidth:400,scrollHeight:50,clientHeight:50});
test("restore desktop after navigation remount, clamp when viewport changes and ignore hidden element",()=>{
 resetSidebarScroll();rememberSidebarScroll(desktop(580));const next=desktop();restoreSidebarScroll(next);assert.equal(next.scrollTop,580);
 rememberSidebarScroll({scrollTop:0,scrollLeft:0,scrollHeight:0,clientHeight:0,scrollWidth:0,clientWidth:0});const resized={...desktop(),clientHeight:1000};restoreSidebarScroll(resized);assert.equal(resized.scrollTop,400);
 assert.equal(clampScroll(-5,100,10),0);assert.equal(clampScroll(Infinity,100,10),0);assert.equal(clampScroll(50,10,100),0);
});
test("mobile horizontal and desktop vertical offsets do not overwrite each other; account change reset",()=>{
 resetSidebarScroll();rememberSidebarScroll(desktop(420));rememberSidebarScroll(mobile(900));const d=desktop(),m=mobile();restoreSidebarScroll(d);restoreSidebarScroll(m);assert.equal(d.scrollTop,420);assert.equal(m.scrollLeft,900);
 resetSidebarScroll();restoreSidebarScroll(d);restoreSidebarScroll(m);assert.equal(d.scrollTop,0);assert.equal(m.scrollLeft,0);
});
test("sidebar keeps Interview Prep, removes only mock link, restores before paint and saves before link activation",()=>{
 const source=readFileSync(new URL("../src/components/Sidebar.jsx",import.meta.url),"utf8");
 assert.doesNotMatch(source,/Mock Interview|to="\/interview"/);
 assert.match(source,/to="\/interview-prep"/);assert.match(source,/to="\/progress"/);
 assert.match(source,/useLayoutEffect\(\(\)=>/);assert.match(source,/restoreSidebarScroll\(element\)/);
 assert.match(source,/onClickCapture=\{e=>rememberSidebarScroll\(e.currentTarget\)\}/);
 assert.match(source,/aria-current/);assert.match(source,/subscribeAccount\(resetSidebarScroll\)/);
 assert.doesNotMatch(source,/localStorage|sessionStorage/);
});
