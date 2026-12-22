import {test} from "node:test";
import assert from "node:assert/strict";
import {safeApplyUrl, opportunityError, opportunityTime} from "../src/components/jobs/opportunityUtils.js";
test("only safe HTTPS original links",()=>{
 assert.equal(safeApplyUrl("https://example.org/apply"),"https://example.org/apply");
 for(const x of ["javascript:alert(1)","http://example.org","https://a:b@example.org","https://127.0.0.1","https://localhost","https://host.internal","/api/jobs",null]) assert.equal(safeApplyUrl(x),null);
});
test("distinct quota and configuration errors, generic fallback",()=>{
 assert.equal(opportunityError({response:{status:429,data:{message:"Free quota exhausted"}}}),"Free quota exhausted");
 assert.equal(opportunityError({response:{status:503,data:{message:"Setup required"}}}),"Setup required");
 assert.match(opportunityError({response:{status:401}}),/Sign in/);
 assert.equal(opportunityError({message:"private credentials"}),"Live search is unavailable. Try again later.");
 assert.equal(opportunityTime("invalid"),"Unknown");
});
