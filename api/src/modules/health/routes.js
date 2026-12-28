const repo=require('./repository');
const {validate,profile,checkin}=require('./validation');
const {hasConsent}=require('../consents/service');
const {ApiError}=require('../../utils/errors');
module.exports=function(router,pool,authenticate){
  // Serialize with consent changes on the same user row.
  const handle=(schema,write)=>async(req,res)=>{
    const db=await pool.connect(), id=req.userId;
    try {
      await db.query('BEGIN');
      await db.query('SELECT user_pid FROM users WHERE user_pid=$1 FOR UPDATE',[id]);
      for(const purpose of ['Service use','Health data']){
        if(!await hasConsent(db,id,purpose)) throw new ApiError(403,
          purpose==='Health data'?'HEALTH_CONSENT_REQUIRED':'SERVICE_CONSENT_REQUIRED','Consent required');
      }
      if(write) await write(db,id,validate(schema,req.body));
      const result=await repo.read(db,id);
      await db.query('COMMIT');
      res.status(schema===checkin?201:200).json(result);
    }catch(e){await db.query('ROLLBACK');throw e;}
    finally{db.release();}
  };
  router.get('/health-space',authenticate,handle());
  router.put('/health-space/profile',authenticate,handle(profile,repo.save));
  router.post('/health-space/checkins',authenticate,handle(checkin,repo.add));
};
