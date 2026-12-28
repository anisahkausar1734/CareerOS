import test from "node:test";
import assert from "node:assert/strict";
import {REFINEMENT_ORGANIZATION_NAMES,suggestRefinementOrganizations} from "../src/utils/refinementOrganizationSuggestions.js";
test("curated organization names are distinct with technology, engineering and research examples",()=>{
 assert.equal(new Set(REFINEMENT_ORGANIZATION_NAMES).size,REFINEMENT_ORGANIZATION_NAMES.length);
 assert.ok(suggestRefinementOrganizations("M").includes("Microsoft"));
 assert.ok(suggestRefinementOrganizations("tcs").includes("Tata Consultancy Services (TCS)"));
 assert.ok(suggestRefinementOrganizations("siem").includes("Siemens"));
 assert.ok(suggestRefinementOrganizations("isro").includes("Indian Space Research Organisation (ISRO)"));
 assert.ok(suggestRefinementOrganizations("andhra").includes("Andhra University"));
});
test("prefix first, bounded list and free custom input without fabricated matches",()=>{
 assert.equal(suggestRefinementOrganizations("g",1)[0],"Google");
 assert.equal(suggestRefinementOrganizations("I",3).length,3);
 assert.deepEqual(suggestRefinementOrganizations(""),[]);
 assert.deepEqual(suggestRefinementOrganizations("Fictional local organization without match"),[]);
});
