const {test}=require('node:test')
const assert=require('node:assert/strict')
const {randomBytes}=require('node:crypto')
const {hashPhone,encryptIdentity}=require('../src/utils/identity')
const {CONSENT_VERSION}=require('../src/modules/consents/texts')
const {isolated}=require('./rollback')

test('Jeu de données fictif du plan, dans une transaction annulée',{skip:!process.env.CHIFAA_ROLLBACK},async t=>{
 const {db,pool}=await isolated()
 t.after(()=>pool.end())
 const {rows}=await db.query(`INSERT INTO users(age_band,governorate,preferred_language,age_confirmed_18plus)
   SELECT (ARRAY['18–29','30–39','40–49','50–59','60+'])[i%5+1],
   (ARRAY['TN-11','TN-12','TN-51'])[i%3+1],'French',true FROM generate_series(1,200) i RETURNING user_pid`)
 const encryption=randomBytes(32),lookup=randomBytes(32)
 for(const [i,row] of rows.entries()){
  const phone='+216'+String(i).padStart(8,'0')
  await db.query('INSERT INTO identities(user_pid,phone_number_enc,phone_hash) VALUES($1,$2,$3)',[row.user_pid,encryptIdentity(phone,encryption),hashPhone(phone,lookup)])
 }
 await db.query(`INSERT INTO consents(user_pid,consent_purpose,consent_version,consent_status,given_at,capture_method)
   SELECT user_pid,purpose,$1,'Given',now(),'In-app' FROM users CROSS JOIN unnest(ARRAY['Service use','Health data']) AS purpose`,[CONSENT_VERSION])
 await db.query(`INSERT INTO kb_items(title,topic,content_text,language,source_type,source_reference,content_version)
   SELECT 'Fiche fictive '||i,'Organisation','Contenu fictif - non validé','French','Test','CHIFAA','v1.0' FROM generate_series(1,50) i;
   INSERT INTO organisations(org_name,service_type,governorate,verified_date,contact_phone)
   SELECT 'Service fictif '||i,'Peers','TN-11',CURRENT_DATE,'00000000' FROM generate_series(1,30) i;
   INSERT INTO organisation_languages SELECT org_id,'French' FROM organisations;
   INSERT INTO chat_sessions(user_pid,channel) SELECT user_pid,'App' FROM users LIMIT 100;
   INSERT INTO messages(session_id,sender_role,message_text)
   SELECT session_id,CASE WHEN i%2=1 THEN 'User' ELSE 'AI' END,'Message fictif '||i FROM chat_sessions CROSS JOIN generate_series(1,5) i;`)
 for(const [table,count] of Object.entries({users:200,identities:200,kb_items:50,organisations:30,messages:500})){
  assert.equal((await db.query('SELECT count(*)::int n FROM '+table)).rows[0].n,count)
 }
})