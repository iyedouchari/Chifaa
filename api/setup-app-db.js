// Provision once from the isolated developer cluster. Never reuse or reset a database.
const fs=require('node:fs');
const {Client}=require('pg');
const crypto=require('node:crypto');
const original=fs.readFileSync('.env','utf8');
const url=new URL(require('dotenv').parse(original).DATABASE_URL);
if(url.hostname!=='127.0.0.1'||url.port!=='55438'||url.pathname!=='/postgres') throw Error('Expected isolated local cluster');
const random=()=>crypto.randomBytes(32).toString('hex');
async function setup(){
  const admin=new Client({connectionString:url.href});
  await admin.connect();
  try{
    await admin.query('CREATE DATABASE chifaa');
  }finally{await admin.end();}
  url.pathname='/chifaa';
  const db=new Client({connectionString:url.href});
  await db.connect();
  try{
    for(const file of ['schema','migrations/002_decisions']){
      await db.query(fs.readFileSync('../db/'+file+'.sql','utf8'));
    }
    url.username='chifaa_app';
    url.password=random();
    await db.query(`BEGIN;
      CREATE ROLE chifaa_app LOGIN PASSWORD '${url.password}';
      REVOKE CONNECT ON DATABASE chifaa FROM PUBLIC;
      GRANT CONNECT ON DATABASE chifaa TO chifaa_app;
      GRANT USAGE ON SCHEMA public TO chifaa_app;
      GRANT SELECT,INSERT,UPDATE ON users,consents,health_profiles TO chifaa_app;
      GRANT UPDATE(display_name_enc) ON identities TO chifaa_app;
     GRANT SELECT,INSERT ON identities,health_checkins,checkin_side_effects TO chifaa_app;
      GRANT SELECT,INSERT,DELETE ON health_profile_treatments TO chifaa_app;
      GRANT SELECT ON staff TO chifaa_app;
      GRANT USAGE ON SEQUENCE consent_seq TO chifaa_app;
      COMMIT;`);
    await db.query(fs.readFileSync('../db/migrations/003_workflows.sql','utf8'));
    await db.query(fs.readFileSync('../db/migrations/004_chat_faq.sql','utf8'));
    await db.query(fs.readFileSync('../db/migrations/006_clinical_reviews.sql','utf8'));
    fs.writeFileSync('.env.admin','DATABASE_URL='+require('dotenv').parse(original).DATABASE_URL+'\n',{flag:'wx'});
    fs.writeFileSync('.env',original.replace(/^DATABASE_URL=.*$/m,()=> 'DATABASE_URL='+url.href)
      .replace(/^(JWT_SECRET|ENCRYPTION_KEY|PHONE_HASH_KEY)=.*$/gm,(_,key)=>key+'='+random())
      .replace(/^CHIFAA_TEST_DATABASE_URL=.*$/m,''));
  }finally{await db.end();}
}
setup().catch(e=>{console.error(e.code||e.name);process.exitCode=1;});
