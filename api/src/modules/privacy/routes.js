const {z,text,parse,role,transaction,patient,audit,missing,conflict}=require('../../utils/operations')
const {readProfile}=require('../users/profile')
const {decryptIdentity}=require('../../utils/identity')
const consents=require('../consents/service')
const health=require('../health/repository')
const chat=require('../chat/repository')
const requestFields='request_id,record_type,received_at,closed_at'
const deletions="record_type='Deletion request'"
async function exportProfile(db,id,key){
 await patient(db,id)
 const profile=await readProfile(db,id,key)
 const result={profile,consents:await consents.list(db,id)}
 result.requests=(await db.query('SELECT '+requestFields+' FROM data_requests WHERE user_pid=$1 ORDER BY received_at',[id])).rows
 if(await consents.hasConsent(db,id,'Health data')){
  const {profile:journey,history}=await health.read(db,id)
  result.health={profile:journey,history}
  result.chats=await chat.history(db,id)
 }
 return result
}
async function requestDeletion(db,id){
 await patient(db,id)
 const pending=await db.query(`SELECT ${requestFields} FROM data_requests WHERE user_pid=$1 AND ${deletions} AND closed_at IS NULL`,[id])
 if(pending.rowCount)return pending.rows[0]
 return (await db.query(`INSERT INTO data_requests(user_pid,record_type) VALUES($1,'Deletion request') RETURNING ${requestFields}`,[id])).rows[0]
}
async function close(db,id,actor,body){
 const {rows:[request]}=await db.query(`SELECT user_pid,closed_at FROM data_requests
   WHERE request_id=$1 AND ${deletions} FOR UPDATE`,[id])
 if(!request)throw missing()
 if(request.closed_at||!request.user_pid)throw conflict()
 const result=await db.query(`UPDATE data_requests SET closed_at=CURRENT_DATE,handled_by=$2,outcome=$3
    WHERE request_id=$1 RETURNING ${requestFields},outcome`,[id,actor,body.outcome])
 if(body.delete_account){
  const deleted=await db.query('DELETE FROM users WHERE user_pid=$1',[request.user_pid])
  if(!deleted.rowCount)throw conflict()
 }
 await audit(db,actor,'data_requests',id,body.delete_account?'Delete':'Edit','Support')
 return {...result.rows[0],deleted:body.delete_account}
}
module.exports=(router,pool,auth,staff,config)=>{
 router.get('/me/export',auth,async(req,res)=>res.json(await transaction(pool,db=>exportProfile(db,req.userId,config.encryptionKey))))
 router.post('/me/deletion',auth,async(req,res)=>{
  parse(z.strictObject({record_type:z.literal('Deletion request')}),req.body)
  res.json(await transaction(pool,db=>requestDeletion(db,req.userId)))
 })
 const manager=role('Data steward')
 router.get(['/staff/deletions','/staff/deletions/:id'],staff,manager,async(req,res)=>{
  const id=req.params.id
  const rows=await transaction(pool,async db=>{
   const result=await db.query(`SELECT ${requestFields},handled_by,outcome FROM data_requests
    WHERE ${deletions} AND ($1::text IS NULL OR request_id=$1) ORDER BY closed_at NULLS FIRST,received_at`,[id])
   if(id&&!result.rowCount)throw missing()
   await audit(db,req.staff.sub,'data_requests',id||'queue','Read','Support')
   return result.rows
  })
  res.json(id?rows[0]:{items:rows})
 })
 router.get('/staff/deletions/:id/consents',staff,manager,async(req,res)=>{
  const items=await transaction(pool,async db=>{
   const {rows:[request]}=await db.query(`SELECT user_pid FROM data_requests WHERE ${deletions}
    AND request_id=$1 AND closed_at IS NULL FOR SHARE`,[req.params.id])
   if(!request?.user_pid)throw missing()
   await audit(db,req.staff.sub,'consents',req.params.id,'Read','Support')
   return (await consents.list(db,request.user_pid)).map(({consent_purpose,consent_version,consent_status,decided_at})=>
    ({consent_purpose,consent_version,consent_status,decided_at}))
  })
  res.json({items})
 })
 router.post('/staff/deletions/:id/identity',staff,manager,async(req,res)=>{
  parse(z.strictObject({purpose:z.literal('Verify deletion request')}),req.body)
  const result=await transaction(pool,async db=>{
   const {rows:[request]}=await db.query(`SELECT user_pid FROM data_requests WHERE ${deletions}
     AND request_id=$1 AND closed_at IS NULL FOR SHARE`,[req.params.id])
   if(!request?.user_pid)throw missing()
   const {rows:[identity]}=await db.query('SELECT display_name_enc,phone_number_enc FROM identities WHERE user_pid=$1',[request.user_pid])
   if(!identity)throw missing()
   await audit(db,req.staff.sub,'identities',req.params.id,'Read','Support')
   const phone=decryptIdentity(identity.phone_number_enc,config.encryptionKey)
   return {phone_suffix:phone.slice(-2),display_name:identity.display_name_enc
     ?decryptIdentity(identity.display_name_enc,config.encryptionKey):undefined}
  })
  res.json(result)
 })
 router.post('/staff/deletions/:id/close',staff,manager,async(req,res)=>{
  const body=parse(z.strictObject({outcome:text(500),delete_account:z.boolean().default(false)}),req.body)
  res.json(await transaction(pool,db=>close(db,req.params.id,req.staff.sub,body)))
 })
}