import {test} from "node:test";
import assert from "node:assert/strict";
import {normalizeRepository,reviewError} from "../src/utils/repositoryEvidence.js";
test("public exact GitHub URLs only",()=>{
 assert.equal(normalizeRepository("https://github.com/Owner/Repo.git"),"https://github.com/owner/repo");
 for(const value of ["http://github.com/a/b","https://github.com.evil.test/a/b","https://github.com/a/b/tree/main","https://github.com/a/b?x=1","https://github.com/a/%2e%2e","https://github.com/a/..","https://user@github.com/a/b","https://github.com/a/b#x","https://github.com:443/a/b"])assert.equal(normalizeRepository(value),null);
});
test("rate limits and unavailable repositories are honest",()=>{
 assert.match(reviewError({response:{status:429}}),/rate limit/);
 assert.match(reviewError({response:{status:404}}),/Private repositories/);
});
