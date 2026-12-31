// Test harness for the existing Express app. No fixture endpoints or permanent records.
const {isolated}=require('./rollback')
const {randomBytes}=require('node:crypto')
const argon=require('argon2')
const {createApp}=require('../src/app')
const {OtpStore}=require('../src/modules/auth/otp')
const {loadConfig}=require('../src/config')
const fs=require('node:fs')
const config=loadConfig()
const url=new URL(config.databaseUrl)
if(config.nodeEnv!=='development'||url.hostname!=='127.0.0.1'||url.pathname!=='/chifaa')throw Error('Local CHIFAA development only')

const key=()=>randomBytes(32)
async function start(){
 const {db,pool}=await isolated({appRole:false})
 try{
  for(const [id,role] of Object.entries({admin:'Admin',clinical:'Clinical reviewer',content:'Content team',safety:'Safety reviewer',data:'Data steward'})){
   await db.query('INSERT INTO staff(staff_id,login,role,password_hash,mfa_enabled) VALUES($1,$1,$2,$3,false)',[id,role,await argon.hash('navigation-test')])
  }
  await db.query('SET LOCAL ROLE chifaa_app')
  await db.query(`INSERT INTO kb_items(title,topic,content_text,language,source_type,source_reference,
   evidence_level,local_applicability,content_version,expiry_date)
   VALUES ('Atelier fictif','Accompagnement','Fiche fictive','French','Test','Université','Low','Applies','v1.0',CURRENT_DATE+60);
   WITH service AS (
     INSERT INTO organisations(org_name,governorate,service_type,address,contact_phone,cost,verified_date,verification_method)
     VALUES ('Relais fictif','TN-11','Peers','Local fictif','00000000','Free',CURRENT_DATE-400,'Site visit') RETURNING org_id
   ) INSERT INTO organisation_languages(org_id,language) SELECT org_id,'French' FROM service`)
  await db.query(`INSERT INTO safety_events(trigger_type,severity) VALUES ('Essai isolé','Critical');
   WITH subject AS (
    INSERT INTO users(age_band,governorate,preferred_language,age_confirmed_18plus)
    VALUES ('30–39','TN-11','French',true) RETURNING user_pid
   ), evidence AS (
    INSERT INTO consents(user_pid,consent_purpose,consent_version,consent_status,given_at,capture_method)
    SELECT user_pid,'Service use','v0.2','Given',now(),'In-app' FROM subject RETURNING user_pid
   ) INSERT INTO data_requests(user_pid,record_type) SELECT user_pid,'Deletion request' FROM evidence`)
  await db.query(`WITH sheet AS (
    INSERT INTO kb_items(title,topic,content_text,language,source_type,source_reference,
   evidence_level,local_applicability,content_version,expiry_date,approval_status,clinical_reviewer,review_date)
    VALUES ('Accompagnement fictif','Accompagnement','Fiche fictive','French','Test','Université','Low','Applies','v1.0',CURRENT_DATE+60,'Clinically approved','clinical',CURRENT_DATE) RETURNING content_id
   ), conversation AS (
    INSERT INTO chat_sessions(user_pid,channel) SELECT user_pid,'App' FROM users LIMIT 1 RETURNING session_id
   ) INSERT INTO messages(session_id,sender_role,message_text,content_id)
     SELECT session_id,'AI','Fiche fictive',content_id FROM conversation CROSS JOIN sheet`)
  const keys={jwtSecret:key(),encryptionKey:key(),phoneHashKey:key()}
  const otpStore=new OtpStore({key:keys.phoneHashKey,deliver(){},codeFactory:()=> '638204'})
  const app=createApp({pool,config:{...config,...keys,demoOtp:true},otpStore})
  const server=app.listen(18080,'127.0.0.1',()=>console.log('Navigation API ready'))
  await new Promise(resolve=>{
   const timeout=setTimeout(resolve,600000)
   const stop=setInterval(()=>{if(fs.existsSync(process.env.NAVIGATION_STOP_FILE||'navigation-stop.log'))resolve()},500)
   server.on('error',resolve)
   server.on('close',()=>{clearInterval(stop);clearTimeout(timeout)})
   process.once('SIGINT',resolve)
   process.once('SIGTERM',resolve)
  })
  await new Promise(resolve=>server.close(resolve))
 }finally{
  await pool.end()
  console.log('Navigation fixtures rolled back')
 }
}
start().catch(e=>{console.error(e.code||e.name);process.exitCode=1})
