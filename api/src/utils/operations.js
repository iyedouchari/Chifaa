const {z}=require('zod')
const {ApiError,invalid}=require('./errors')
const {hasConsent}=require('../modules/consents/service')
const missing=()=>new ApiError(404,'NOT_FOUND','Ressource introuvable')
const conflict=()=>new ApiError(409,'INVALID_STATE','Transition impossible')
const blocked=()=>new ApiError(403,'FORBIDDEN','Accès refusé')
function parse(schema,value){
 const result=schema.safeParse(value)
 if(!result.success)throw invalid('Champs invalides : '+result.error.issues.map(i=>i.path.join('.')).join(', '))
 return result.data
}
async function transaction(pool,fn){
 const db=await pool.connect()
 try{
  await db.query('BEGIN')
  const result=await fn(db)
  await db.query('COMMIT')
  return result
 }catch(error){await db.query('ROLLBACK');throw error}
 finally{db.release()}
}
async function patient(db,id,health=false){
 const user=await db.query('SELECT 1 FROM users WHERE user_pid=$1 FOR UPDATE',[id])
 if(!user.rowCount)throw new ApiError(401,'ACCOUNT_UNAVAILABLE','Compte indisponible')
 if(!await hasConsent(db,id,'Service use'))throw new ApiError(403,'SERVICE_CONSENT_REQUIRED','Consentement au service requis')
 if(health&&!await hasConsent(db,id,'Health data'))throw new ApiError(403,'HEALTH_CONSENT_REQUIRED','Consentement santé requis')
}
function audit(db,staff,table,id,action='Edit',purpose='Maintenance'){
 return db.query('INSERT INTO access_log(staff_id,table_name,record_ref,action,purpose) VALUES($1,$2,$3,$4,$5)',[staff,table,id,action,purpose])
}
function role(...roles){
 return (req,res,next)=>roles.includes(req.staff.role)?next():next(blocked())
}
const text=n=>z.string().trim().min(1).max(n)
const today=()=>new Date().toISOString().slice(0,10)
const empty=z.strictObject({})
module.exports={z,text,today,empty,role,parse,transaction,patient,audit,missing,blocked,conflict}