import test from "node:test";
import assert from "node:assert/strict";
import {readFileSync} from "node:fs";
import {normalizeTheme,readTheme,writeTheme,THEME_KEY,getTheme,setTheme,initializeTheme,subscribeTheme} from "../src/utils/themePreference.js";
const text=p=>readFileSync(new URL("../src/"+p,import.meta.url),"utf8");
test("theme defaults to original light and stores only a normalized device preference",()=>{
 const values=new Map(),storage={getItem:k=>values.get(k),setItem:(k,v)=>values.set(k,v)};
 assert.equal(readTheme(storage),"light");
 assert.equal(writeTheme(storage,"dark"),"dark");
 assert.equal(readTheme(storage),"dark");
 assert.deepEqual([...values],[["careeros-theme","dark"]]);
 assert.equal(writeTheme(storage,"invalid"),"light");
 assert.equal(normalizeTheme({email:"fictional@example.test"}),"light");
 const denied={getItem(){throw Error("denied")},setItem(){throw Error("denied")}};
 assert.equal(readTheme(denied),"light");assert.equal(writeTheme(denied,"dark"),"dark");
 assert.equal(THEME_KEY,"careeros-theme");
});
test("theme updates controls without account or API dependency, and supports storage denial",()=>{
 let changes=0;const unsubscribe=subscribeTheme(()=>changes++);
 initializeTheme();assert.equal(getTheme(),"light");
 setTheme("dark");assert.equal(getTheme(),"dark");
 setTheme("light");assert.equal(getTheme(),"light");
 unsubscribe();assert.equal(changes,3);
 assert.doesNotMatch(text("utils/themePreference.js"),/axios|fetch\(|getAccount|studentId/);
 const toggle=text("components/ThemeToggle.jsx");
 assert.match(toggle,/aria-pressed=\{dark\}/);assert.match(toggle,/aria-label="Dark mode"/);
 assert.match(text("components/dashboard/HomeTopbar.jsx"),/<ThemeToggle\/>/);
 assert.match(text("routes/AppRoutes.jsx"),/<ThemeToggle standalone\/>/);
});
test("dark color pairs maintain contrast and original CSS stays opt-in",()=>{
 const css=text("styles/careerDark.css");
 assert.match(css,/html\[data-career-theme="dark"\]/);
 const luminance=h=>{let x=h.match(/../g).map(s=>parseInt(s,16)/255).map(v=>v<=.04045?v/12.92:((v+.055)/1.055)**2.4);return x[0]*.2126+x[1]*.7152+x[2]*.0722};
 const ratio=(a,b)=>(Math.max(luminance(a),luminance(b))+.05)/(Math.min(luminance(a),luminance(b))+.05);
 for(const [fg,bg] of [["f1eff9","1c2030"],["adb2c8","1c2030"],["bdadff","302a4c"],["ffb4bc","422833"],["9ce6b8","1e382f"],["b2d9ff","20384f"],["ffe0a4","423523"],["ffffff","6050ca"]])assert.ok(ratio(fg,bg)>=4.5,fg+" on "+bg);
 assert.doesNotMatch(css,/filter:\s*invert/);
});
