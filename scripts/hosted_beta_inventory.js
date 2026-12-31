/* mongosh read-only adapter for documented quiesced operator drill.
 * Run from repository root in an explicitly selected, dedicated beta DB.
 * No deletion, write, URI, credentials, emails, IDs, record values or tokens are printed.
 * Mongo shell integration is intentionally not presumed validated by Node unit tests. */
(() => {
 const {plan,PERMITTED,EMPTY,OWNED}=require(process.cwd()+"/scripts/hosted_beta_cleanup_plan.cjs");
 const expectedDb=process.env.CAREEROS_BETA_EXPECTED_DB;
 const ownerId=process.env.CAREEROS_BETA_PENDING_OWNER;
 const rawVersion=process.env.CAREEROS_BETA_PENDING_VERSION||"";
 if(!/^careeros_hosted_beta_[a-z0-9_]{3,17}$/.test(expectedDb||"")||db.getName()!==expectedDb||
    !/^[0-9a-f]{24}$/.test(ownerId||"")||!/^\d{1,12}$/.test(rawVersion))throw Error("BETA_CLEANUP_REFUSED:TARGET_CONFIG");
 const quiesced=process.env.CAREEROS_BETA_MAINTENANCE==="APP_STOPPED_WRITERS_REVOKED_BACKUP_VERIFIED";
 const counts={};
 for(const info of db.getCollectionInfos()){
  const name=info.name;
  if(info.type!=="collection"||(!Object.hasOwn(PERMITTED,name)&&!EMPTY.has(name)))throw Error("BETA_CLEANUP_REFUSED:UNKNOWN_COLLECTION");
  counts[name]=db.getCollection(name).countDocuments({}, {limit:Object.hasOwn(PERMITTED,name)?PERMITTED[name]+1:1});
 }
 const strId=value=>typeof value==="string"?value:value?.toHexString?.();
 const date=value=>value instanceof Date?value.toISOString():null;
 const numeric=value=>typeof value==="number"?value:Number(value?.toString?.());
 const fetch=(name,projection)=>db.getCollection(name).find({},projection).limit(PERMITTED[name]+1).toArray();
 const rows={users:fetch("users",{_id:1,email:1,role:1,ownershipSchema:1,authVersion:1,isActive:1,deletionPending:1,betaPrivacyVersion:1,betaAdultAcceptedAt:1,betaConsentAt:1}).map(r=>({
  id:r._id?.toHexString?.(),email:r.email,role:r.role,ownershipSchema:numeric(r.ownershipSchema),authVersion:numeric(r.authVersion),active:r.isActive,pending:r.deletionPending,privacyVersion:r.betaPrivacyVersion,consentAt:date(r.betaConsentAt),adultAt:date(r.betaAdultAcceptedAt)
 }))};
 for(const collection of OWNED){
  const token=collection==="account_tokens";
  rows[collection]=fetch(collection,token?{_id:1,email:1,accountId:1}:{_id:1,email:1,ownerAccountId:1}).map(r=>({
    id:strId(r._id),email:r.email,accountId:token?r.accountId:undefined,ownerAccountId:token?undefined:r.ownerAccountId
  }));
 }
 const result=plan({database:db.getName(),counts,rows},{expectedDb,ownerId,authVersion:Number(rawVersion),quiesced});
 print(JSON.stringify(result));
})();
