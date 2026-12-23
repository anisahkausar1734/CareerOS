import test from "node:test";
import assert from "node:assert/strict";
import {readFileSync} from "node:fs";
const source=p=>readFileSync(new URL("../src/"+p,import.meta.url),"utf8");
test("controlled mailbox account has no student workspace or profile API requests",()=>{
 const gate=source("components/ProtectedRoute.jsx");
 assert.match(gate,/account\?\.mailValidation===true/);
 assert.match(gate,/pathname==="\/account-security"\?children:<Navigate to="\/account-security"/);
 const page=source("pages/LoginPage.jsx");
 assert.ok(page.indexOf('if(response.mailValidation===true)')<page.indexOf('await getStudentProfile(response.email)'));
 assert.match(source("pages/AccountSecurityPages.jsx"),/Controlled email validation only/);
 assert.match(source("pages/AccountSecurityPages.jsx"),/IS_HOSTED_BUILD\|\|mailValidation/);
});
