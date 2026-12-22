import { test } from "node:test";
import assert from "node:assert/strict";
import {externalUrl,focusedResource} from "../src/utils/learningLinks.js";
test("only reviewed documentation hosts and ordinary YouTube search URLs",()=>{
 assert.equal(externalUrl("https://git-scm.com/book/en/v2"),"https://git-scm.com/book/en/v2");
 assert.equal(externalUrl("https://www.youtube.com/results?search_query=Git+tutorial",true),"https://www.youtube.com/results?search_query=Git+tutorial");
 for(const bad of ["javascript:alert(1)","https://unknown.example.org","http://git-scm.com","https://user@git-scm.com"])assert.equal(externalUrl(bad),null);
 assert.equal(externalUrl("https://www.youtube.com/watch?v=x",true),null);
 assert.equal(externalUrl("https://www.youtube.com.evil.test/results?search_query=Git",true),null);
});
test("roadmap topic only focuses an existing local card",()=>{
 const cards=[{title:"Practice Git",topic:"Git"},{title:"Practice SQL",topic:"SQL"}];
 assert.equal(focusedResource(cards,"Practice SQL"),cards[1]);
 assert.equal(focusedResource(cards,"Git"),cards[0]);
 assert.equal(focusedResource(cards,"private arbitrary value"),null);
});
