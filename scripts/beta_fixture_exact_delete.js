/* Test-only on two fixed disposable CI fixture DBs; no arbitrary arguments or live mode. */
(() => {
 const name=process.env.CAREEROS_BETA_EXPECTED_DB;
 if(process.env.GITHUB_ACTIONS!=='true'||process.env.GITHUB_REF!=='refs/heads/validation-beta-data'||
    process.env.GITHUB_REPOSITORY!=='anisahkausar1734/CareerOS'||!['careeros_hosted_beta_fixture','careeros_hosted_beta_restore'].includes(name)||db.getName()!==name||
    process.env.CAREEROS_BETA_PENDING_OWNER!=='0123456789abcdef01234567'||process.env.CAREEROS_BETA_PENDING_VERSION!=='3'||
    process.env.CAREEROS_BETA_MAINTENANCE!=='APP_STOPPED_WRITERS_REVOKED_BACKUP_VERIFIED')throw Error('Refuse nonfixture');
 const owner=process.env.CAREEROS_BETA_PENDING_OWNER;
 const filter={_id:ObjectId(owner),role:'STUDENT',ownershipSchema:1,betaPrivacyVersion:'beta-v1',isActive:false,deletionPending:true,authVersion:3};
 const target=db.users.findOne(filter,{_id:1,email:1});assert(target);assert.equal(target.email,'student@fixture-college.edu');assert.equal(db.users.countDocuments(filter),1);
 for(const [n,k,expected] of [['account_tokens','accountId',0],['local_roadmap_completions','ownerAccountId',1],['student_profiles','ownerAccountId',1]]){
  const c=db.getCollection(n),query={email:target.email,[k]:owner};
  assert.equal(c.countDocuments({$and:[{$or:[{email:target.email},{[k]:owner}]},{$nor:[query]}]}),0);
  assert.equal(c.countDocuments(query),expected);const result=c.deleteMany(query);assert(result.acknowledged);assert.equal(result.deletedCount,expected);assert.equal(c.countDocuments(query),0);
 }
 const result=db.users.deleteOne({...filter,email:target.email});assert(result.acknowledged);assert.equal(result.deletedCount,1);
 assert.equal(db.users.countDocuments(),1);assert.equal(db.users.countDocuments({_id:ObjectId('0123456789abcdef01234568'),isActive:true}),1);
 assert.equal(db.student_profiles.countDocuments({ownerAccountId:'0123456789abcdef01234568'}),1);assert.equal(db.local_roadmap_completions.countDocuments({ownerAccountId:'0123456789abcdef01234568'}),1);
 assert.equal(db.beta_invitation_claims.countDocuments(),2);assert.equal(db.auth_rate_windows.findOne({_id:'fixture-mail-period'}).count,6);
 print('PASS exact withdrawn owner removed; other owner, claims and monotonic quota retained');
})();
