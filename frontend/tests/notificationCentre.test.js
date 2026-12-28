import test from "node:test";
import assert from "node:assert/strict";
import {NOTIFICATION_DEFAULTS,validNotificationView,validNotificationPreferences,notificationPath,filterNotifications,groupNotifications,notificationWhen} from "../src/utils/notificationCentre.js";
const timestamp="2026-12-28T15:00:00Z";
const entry=(patch={})=>({id:"a".repeat(64),category:"APPLICATIONS",kind:"APPLICATION_DEADLINE",title:"Application deadline",message:"Student-recorded date: 2026-12-29",priority:"HIGH",dueDate:"2026-12-29",occurredAt:null,path:"/application-tracker",recordId:"app-123",read:false,archived:false,...patch});
const view=(entries)=>({revision:0,observedAt:timestamp,today:"2026-12-28",timeZone:"Asia/Kolkata",preferences:{...NOTIFICATION_DEFAULTS},entries,unreadCount:entries.filter(e=>!e.read&&!e.archived).length,unavailableCategories:[],truncated:false});
test("exact safe source routing and validated response; no arbitrary URLs",()=>{
 assert.equal(notificationPath(entry()),"/application-tracker?application=app-123");
 assert.equal(notificationPath(entry({recordId:"../secret"})),"/application-tracker");
 assert.equal(notificationPath(entry({path:"https://example.test"})),null);
 assert.equal(validNotificationView(view([entry()])).entries[0].path,"/application-tracker?application=app-123");
 assert.equal(validNotificationView(view([entry({path:"//example.test"})])),null);
 assert.equal(validNotificationView(view([entry(),entry()])),null);
 assert.equal(validNotificationView({...view([entry()]),unreadCount:8}),null);
 assert.equal(validNotificationView(view([entry({dueDate:"2026-02-30"})])),null);
 assert.equal(validNotificationView({...view([]),unavailableCategories:["PROGRESS"],truncated:true}).truncated,true);
});
test("actual grouped due dates, recent activity, and local status/category/search",()=>{
 const entries=[entry(),entry({id:"b".repeat(64),dueDate:"2026-12-28",read:true}),entry({id:"c".repeat(64),dueDate:"2026-12-27",archived:true}),entry({id:"d".repeat(64),category:"PROGRESS",kind:"PROGRESS_SAVED",path:"/progress",dueDate:null,recordId:null,occurredAt:"2026-12-28T13:00:00Z"})];
 assert.deepEqual(groupNotifications(entries,"2026-12-28").map(g=>g.id),["OVERDUE","TODAY","UPCOMING","RECENT"]);
 assert.equal(filterNotifications(entries,{status:"UNREAD"}).length,2);
 assert.equal(filterNotifications(entries,{status:"ARCHIVED"}).length,1);
 assert.equal(filterNotifications(entries,{category:"PROGRESS"}).length,1);
 assert.equal(filterNotifications(entries,{search:"2026-12-29"}).length,3);
 assert.equal(notificationWhen(entries[0],"2026-12-28",timestamp),"Tomorrow");
 assert.equal(notificationWhen(entries[3],"2026-12-28",timestamp),"2h ago");
});
test("only actual supported preference state",()=>{
 assert.ok(validNotificationPreferences(NOTIFICATION_DEFAULTS));
 assert.ok(validNotificationPreferences({...NOTIFICATION_DEFAULTS,leadDays:0,timeZone:"UTC"}));
 assert.equal(validNotificationPreferences({...NOTIFICATION_DEFAULTS,leadDays:2}),false);
 assert.equal(validNotificationPreferences({...NOTIFICATION_DEFAULTS,timeZone:"Invalid/Zone"}),false);
 assert.equal(validNotificationPreferences({...NOTIFICATION_DEFAULTS,interview:null}),false);
});
