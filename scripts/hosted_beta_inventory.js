(async function () {
/* Read-only beta inventory. No records or identifiers printed. */
const {plan,PERMITTED,EMPTY,OWNED}=require(process.cwd()+"/scripts/hosted_beta_cleanup_plan.cjs");
const expectedDb=process.env.CAREEROS_BETA_EXPECTED_DB;
const ownerId=process.env.CAREEROS_BETA_PENDING_OWNER;
const rawVersion=process.env.CAREEROS_BETA_PENDING_VERSION||"";
const actualDb=db.getName();
if(!/^careeros_hosted_beta_[a-z0-9_]{3,17}$/.test(expectedDb||"")||actualDb!==expectedDb||!(/^[0-9a-f]{24}$/).test(ownerId||"")||!(/^\d{1,12}$/).test(rawVersion))throw Error("BETA_CLEANUP_REFUSED:TARGET_CONFIG");
const quiesced=process.env.CAREEROS_BETA_MAINTENANCE==="APP_STOPPED_WRITERS_REVOKED_BACKUP_VERIFIED";
const counts={};
const infos=await db.getCollectionInfos();
for(let i=0;i<infos.length;i++){
 const info=infos[i],name=info.name;
 if(info.type!=="collection"||(!Object.hasOwn(PERMITTED,name)&&!EMPTY.has(name)))throw Error("BETA_CLEANUP_REFUSED:UNKNOWN_COLLECTION");
 const collection=db.getCollection(name);
 const count=await collection.countDocuments({}, {limit:Object.hasOwn(PERMITTED,name)?PERMITTED[name]+1:1});
 counts[name]=Number(count);
}
const numeric=v=>typeof v==="number"?v:Number(v?.toString?.());
const strId=v=>typeof v==="string"?v:v?.toHexString?.();
const date=v=>v instanceof Date?v.toISOString():null;
const users=db.getCollection("users");
const rawUsers=await users.find({},{_id:1,email:1,role:1,ownershipSchema:1,authVersion:1,isActive:1,deletionPending:1,betaPrivacyVersion:1,betaAdultAcceptedAt:1,betaConsentAt:1}).limit(PERMITTED.users+1).toArray();
const rows={users:rawUsers.map(r=>({id:r._id?.toHexString?.(),email:r.email,role:r.role,ownershipSchema:numeric(r.ownershipSchema),authVersion:numeric(r.authVersion),active:r.isActive,pending:r.deletionPending,privacyVersion:r.betaPrivacyVersion,consentAt:date(r.betaConsentAt),adultAt:date(r.betaAdultAcceptedAt)}))};
for(let i=0;i<OWNED.length;i++){
 const name=OWNED[i],token=name==="account_tokens";
 const collection=db.getCollection(name);
 const projection=token?{_id:1,email:1,accountId:1}:{_id:1,email:1,ownerAccountId:1};
 const raw=await collection.find({},projection).limit(PERMITTED[name]+1).toArray();
 rows[name]=raw.map(r=>({id:strId(r._id),email:r.email,accountId:token?r.accountId:undefined,ownerAccountId:token?undefined:r.ownerAccountId}));
}
const result=plan({database:actualDb,counts,rows},{expectedDb,ownerId,authVersion:Number(rawVersion),quiesced});
print(JSON.stringify(result));

})();
