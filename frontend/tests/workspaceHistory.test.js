import test from "node:test";
import assert from "node:assert/strict";
import {recordWorkspaceEntry,forgetWorkspaceEntry,canGoWorkspaceBack,desktopSidebarExpanded,rememberDesktopSidebar,resetWorkspaceHistory} from "../src/utils/workspaceHistory.js";
test("only consecutive authenticated browser entries may be traversed by Back",()=>{
 resetWorkspaceHistory();recordWorkspaceEntry({index:6,key:"direct",navigation:"POP"});assert.equal(canGoWorkspaceBack(6,"direct"),false);
 recordWorkspaceEntry({index:7,key:"query",navigation:"PUSH"});assert.equal(canGoWorkspaceBack(7,"query"),true);assert.equal(canGoWorkspaceBack(7,"other"),false);
 recordWorkspaceEntry({index:8,key:"next",navigation:"PUSH"});assert.equal(canGoWorkspaceBack(8,"next"),true);
 recordWorkspaceEntry({index:7,key:"query",navigation:"POP"});assert.equal(canGoWorkspaceBack(7,"query"),true);
 recordWorkspaceEntry({index:8,key:"different",navigation:"PUSH"});assert.equal(canGoWorkspaceBack(8,"next"),false);assert.equal(canGoWorkspaceBack(8,"different"),true);
 recordWorkspaceEntry({index:8,key:"replaced",navigation:"REPLACE"});assert.equal(canGoWorkspaceBack(8,"replaced"),true);forgetWorkspaceEntry(7);assert.equal(canGoWorkspaceBack(8,"replaced"),false);
 resetWorkspaceHistory();assert.equal(canGoWorkspaceBack(8,"replaced"),false);
});
test("unknown branch, unobserved history gap and session change do not navigate outside workspace",()=>{
 resetWorkspaceHistory();recordWorkspaceEntry({index:1,key:"first",navigation:"POP"});recordWorkspaceEntry({index:4,key:"gap",navigation:"PUSH"});assert.equal(canGoWorkspaceBack(4,"gap"),false);
 recordWorkspaceEntry({index:1,key:"unfamiliar",navigation:"POP"});assert.equal(canGoWorkspaceBack(4,"gap"),false);
 assert.equal(desktopSidebarExpanded(),true);rememberDesktopSidebar(false);assert.equal(desktopSidebarExpanded(),false);resetWorkspaceHistory();assert.equal(desktopSidebarExpanded(),true);
});
