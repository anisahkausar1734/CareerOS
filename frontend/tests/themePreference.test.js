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
 const tokens=Object.fromEntries([...css.matchAll(/(--[\w-]+):\s*#([0-9a-f]{6})\b/gi)].map(m=>[m[1],m[2].toLowerCase()]));
 assert.equal(tokens["--career-canvas"],"111111");assert.equal(tokens["--dark-sidebar"],"171717");
 assert.equal(tokens["--career-brand"],"7367f0");
 for(const token of ["--career-canvas","--career-surface","--dark-sidebar","--dark-raised","--dark-soft","--career-lavender","--dark-selected","--career-border","--career-ink","--career-secondary-ink","--career-muted"]){
  const color=tokens[token];assert.equal(color.slice(0,2),color.slice(2,4),token+" is neutral");assert.equal(color.slice(2,4),color.slice(4,6),token+" is neutral");
 }
 assert.doesNotMatch(css.slice(css.indexOf("/* Matte neutral charcoal")),/linear-gradient|radial-gradient/);
 for(const background of ["--career-canvas","--dark-sidebar","--career-surface","--dark-raised","--dark-soft","--career-lavender","--dark-selected"]){
  for(const foreground of ["--career-ink","--career-secondary-ink","--career-muted","--career-brand-ink"]){
   assert.ok(ratio(tokens[foreground],tokens[background])>=4.5,foreground+" on "+background);
  }
 }
 for(const [fg,bg] of [["--dark-red","--dark-red-bg"],["--dark-green","--dark-green-bg"],["--dark-blue","--dark-blue-bg"],["--dark-amber","--dark-amber-bg"]])assert.ok(ratio(tokens[fg],tokens[bg])>=4.5,fg+" on "+bg);
 for(const bg of ["--dark-action","--dark-action-hover"])assert.ok(ratio("ffffff",tokens[bg])>=4.5,"white on "+bg);
 assert.ok(ratio(tokens["--dark-line"],tokens["--dark-raised"])>=3,"interactive control outline");
 assert.ok(ratio(tokens["--dark-focus"],tokens["--dark-action"])>=3,"keyboard focus outline on action");
 assert.ok(ratio(tokens["--career-brand"],tokens["--career-surface"])>=3,"decorative brand accent");
 assert.doesNotMatch(css,/filter:\s*invert/);
});
