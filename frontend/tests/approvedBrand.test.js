import test from "node:test";
import assert from "node:assert/strict";
import {readFileSync} from "node:fs";
import {Buffer} from "node:buffer";
import {createHash} from "node:crypto";
const file=p=>readFileSync(new URL("../"+p,import.meta.url));
const text=p=>file(p).toString("utf8"),sha=b=>createHash("sha256").update(b).digest("hex");
test("the two user-approved source PNGs are byte-for-byte unchanged and both exact favicon crops embed them",()=>{
 const light=file("src/assets/brand/careeros-light.png"),dark=file("src/assets/brand/careeros-dark.png");
 assert.equal(sha(light),"739442c14afe3a72b49685df37b9e21b42d156b4092a484eabe5a4f591df3092");
 assert.equal(sha(dark),"ab2920ac39d961e27330d904852565ba3655fc93e0fc82e92ef8455b94b115ad");
 for(const [path,expected] of [["public/favicon.svg",light],["public/favicon-dark.svg",dark]]){
  const embedded=text(path).match(/data:image\/png;base64,([A-Za-z0-9+/=]+)"/)?.[1];assert.ok(embedded);assert.deepEqual(Buffer.from(embedded,"base64"),expected);
 }
 assert.match(text("index.html"),/<title>CareerOS<\/title>/);assert.match(text("index.html"),/id="career-favicon"/);
});
test("reusable accessible brand uses source-specific viewport crops with no external network asset",()=>{
 const css=text("src/styles/careerBrand.css"),brand=text("src/components/CareerOSBrand.jsx");
 assert.match(css,/careeros-light\.png/);assert.match(css,/careeros-dark\.png/);assert.match(css,/data-career-theme="dark"/);assert.match(css,/aspect-ratio:/);assert.doesNotMatch(css,/https?:\/\//);
 assert.match(brand,/role="img" aria-label="CareerOS"/);
 for(const p of ["src/components/Sidebar.jsx","src/components/AuthPageLayout.jsx","src/components/profile/StudentPlanForm.jsx","src/pages/AccountSecurityPages.jsx","src/components/ClosedHostedAccountPage.jsx"])assert.match(text(p),/<CareerOSBrand\b/,p);
 assert.match(text("src/components/dashboard/HomeTopbar.jsx"),/CareerOSBrand className="careeros-collapsed-brand" symbolOnly/);
});

test("favicons keep approved artwork in a padded rounded square without harsh white corners",()=>{
 for(const p of ["public/favicon.svg","public/favicon-dark.svg"]){
  const svg=text(p);
  assert.match(svg,/width="64" height="64" viewBox="0 0 64 64"/);
  assert.match(svg,/<rect x="1" y="1" width="62" height="62" rx="14"\/>/);
  assert.match(svg,/<g clip-path="url\(#rounded-tile\)">/);
  assert.match(svg,/<svg x="1" y="1" width="62" height="62" viewBox="/);
 }
 assert.match(text("public/favicon.svg"),/viewBox="195 220 314 314"/);
 assert.match(text("public/favicon-dark.svg"),/viewBox="180 241 504 504"/);
 assert.match(text("public/favicon.svg"),/filter="url\(#soft-light\)"/);
});
test("Settings is last in approved sidebar, while Account Security remains available through its legacy route",()=>{
 const nav=text("src/components/Sidebar.jsx");
 const links=[...nav.matchAll(/<SidebarItem\s+to="([^"]+)"/g)].map(m=>m[1]);
 assert.deepEqual(links.slice(-2),["/help-feedback","/settings"]);
 assert.equal(links.filter(path=>path==="/settings").length,1);
 assert.equal(links.filter(path=>path==="/account-security").length,0);
 assert.match(nav,/<SidebarItem to="\/settings" icon=\{Settings\} active=\{pathname==="\/settings"\|\|pathname==="\/account-security"\}>Settings<\/SidebarItem>/);
 assert.match(text("src/routes/AppRoutes.jsx"),/path="\/account-security" element=\{<ProtectedRoute><SettingsPage legacy/);
});

test("exact readable tagline appears once under auth-only logo, with no sidebar or setup clutter",()=>{
 const brand=text("src/components/CareerOSBrand.jsx"),css=text("src/styles/careerBrand.css");
 assert.match(brand,/export function CareerOSTagline\(\)/);
 assert.match(brand,/className="careeros-auth-tagline"[^\n]+Built for What's Next\./);
 assert.match(css,/\.careeros-auth-tagline\{[^}]+color:var\(--career-secondary-ink/);
 for(const p of ["src/pages/AccountSecurityPages.jsx","src/components/ClosedHostedAccountPage.jsx"]){
  const page=text(p);
  assert.equal((page.match(/<CareerOSTagline\s*\/>/g)||[]).length,1,p);
  assert.match(page,/<CareerOSBrand className="careeros-auth-brand"\/><\/h1>\s*<CareerOSTagline\s*\/>|<CareerOSBrand className="careeros-auth-brand"\/>\s*<\/h1>\s*<CareerOSTagline\s*\/>|<CareerOSBrand className="careeros-auth-brand"\/>\s*<CareerOSTagline\s*\/>/,p);
 }
const authLayout=text("src/components/AuthPageLayout.jsx");assert.equal((authLayout.match(/<CareerOSTagline\s*\/>/g)||[]).length,1);assert.match(authLayout,/<CareerOSBrand className="careeros-auth-brand"\/>[\s\S]*?<CareerOSTagline\s*\/>/);
 for(const p of ["src/components/Sidebar.jsx","src/components/dashboard/HomeTopbar.jsx","src/components/profile/StudentPlanForm.jsx"])assert.doesNotMatch(text(p),/CareerOSTagline/);
});
