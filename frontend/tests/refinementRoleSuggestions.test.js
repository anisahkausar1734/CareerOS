import test from "node:test";
import assert from "node:assert/strict";
import {REFINEMENT_ROLE_TITLES,suggestRefinementRoles} from "../src/utils/refinementRoleSuggestions.js";
import {RESUME_ROLES} from "../src/utils/resumeCenterReview.js";
test("role suggestions include reviewed roles plus broad engineering and research titles",()=>{
 for(const role of RESUME_ROLES)assert.ok(REFINEMENT_ROLE_TITLES.includes(role));
 assert.equal(new Set(REFINEMENT_ROLE_TITLES).size,REFINEMENT_ROLE_TITLES.length);
 assert.ok(suggestRefinementRoles("A").includes("AI/ML Engineer"));
 assert.ok(suggestRefinementRoles("electrical").includes("Electrical Engineer"));
 assert.ok(suggestRefinementRoles("research").includes("Research Assistant"));
 assert.ok(suggestRefinementRoles("design").some(t=>t.includes("Design")));
});
test("prefix matches first, bounded options; unknown custom title receives no fake results",()=>{
 assert.equal(suggestRefinementRoles("backend")[0],"Backend Engineer");
 assert.equal(suggestRefinementRoles("A",3).length,3);
 assert.deepEqual(suggestRefinementRoles(""),[]);
 assert.deepEqual(suggestRefinementRoles("Independent fictional domain role"),[]);
});
