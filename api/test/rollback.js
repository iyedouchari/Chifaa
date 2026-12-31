// Use the same PostgreSQL cluster and SQL migrations in a transaction-local schema.
// The test client always rolls back and never targets public records.
const {randomBytes}=require('node:crypto')
require('../src/db') // use the same DATE representation as the running server
const {adminClient}=require('../admin')
const fs=require('node:fs')
const path=require('node:path')
async function isolated({appRole=true}={}){
 const db=adminClient()
 await db.connect()
 try{
  await db.query('BEGIN')
  await db.query("SET LOCAL idle_in_transaction_session_timeout='12min'")
  const schema='test_'+randomBytes(8).toString('hex')
  await db.query('CREATE SCHEMA '+schema)
  await db.query('SET LOCAL search_path TO '+schema)
  for(const name of ['schema','migrations/002_decisions','migrations/003_workflows','migrations/004_chat_faq','migrations/006_clinical_reviews','migrations/007_staff_permissions']){
   const sql=fs.readFileSync(path.join(__dirname,'../../db',name+'.sql'),'utf8').replace(/^(BEGIN|COMMIT);\s*$/gm,'')
   await db.query(sql)
  }
  await db.query('GRANT USAGE ON SCHEMA '+schema+' TO chifaa_app')
  await db.query(`GRANT SELECT,INSERT,UPDATE ON users,consents,health_profiles TO chifaa_app;
     GRANT UPDATE(display_name_enc) ON identities TO chifaa_app;
     GRANT SELECT,INSERT ON identities,health_checkins,checkin_side_effects TO chifaa_app;
     GRANT SELECT,INSERT,DELETE ON health_profile_treatments TO chifaa_app;
     GRANT SELECT ON staff TO chifaa_app;
     GRANT USAGE ON SEQUENCE consent_seq TO chifaa_app`)
  if(appRole)await db.query('SET LOCAL ROLE chifaa_app')
  const commands={BEGIN:'SAVEPOINT route',COMMIT:'RELEASE SAVEPOINT route',ROLLBACK:'ROLLBACK TO SAVEPOINT route'}
  const connection={query:(q,p)=>db.query(commands[q]||q,p),release(){}}
  const pool={...connection,connect:async()=>connection,end:async()=>{try{await db.query('ROLLBACK')}finally{await db.end()}}}
  return {db,pool}
 }catch(e){await db.end();throw e}
}
module.exports={isolated}
