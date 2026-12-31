'use strict'
const fs=require('node:fs')
const path=require('node:path')
const {Client}=require('pg')
const dotenv=require('dotenv')
const crypto=require('node:crypto')
const roles=['Data steward','Clinical reviewer','Safety reviewer','Content team']
function adminClient(){
 const admin=new URL(dotenv.parse(fs.readFileSync(path.join(__dirname,'.env.admin'))).DATABASE_URL)
 const app=new URL(dotenv.parse(fs.readFileSync(path.join(__dirname,'.env'))).DATABASE_URL)
 if(admin.host!==app.host||app.hostname!=='127.0.0.1'||app.pathname!=='/chifaa')throw Error('Local chifaa cluster required')
 admin.pathname=app.pathname
 return new Client({connectionString:admin.href})
}
async function main(){
 const db=adminClient()
 await db.connect()
 try{
  if(process.argv[2]==='migrate-staff'){
   await db.query(fs.readFileSync(path.join(__dirname,'../db/migrations/007_staff_permissions.sql'),'utf8'))
  }else if(process.argv[2]==='migrate-reviews'){
   await db.query(fs.readFileSync(path.join(__dirname,'../db/migrations/006_clinical_reviews.sql'),'utf8'))
  }else if(process.argv[2]==='migrate-name'){
   await db.query(fs.readFileSync(path.join(__dirname,'../db/migrations/005_display_name.sql'),'utf8'))
  }else if(process.argv[2]==='migrate'){
   await db.query(fs.readFileSync(path.join(__dirname,'../db/migrations/003_workflows.sql'),'utf8'))
   console.log('003 applied')
   await db.query(fs.readFileSync(path.join(__dirname,'../db/migrations/004_chat_faq.sql'),'utf8'))
   await db.query(fs.readFileSync(path.join(__dirname,'../db/migrations/007_staff_permissions.sql'),'utf8'))
  }else if(process.argv[2]==='migrate-faq'){
   await db.query(fs.readFileSync(path.join(__dirname,'../db/migrations/004_chat_faq.sql'),'utf8'))
   console.log('004 applied')
  }else if(process.argv[2]==='init-staff'){
   const credentials=JSON.parse(fs.readFileSync(0,'utf8').trim())
   await db.query('BEGIN')
   try{
    for(const [index,login] of ['donnees','clinique','securite','contenu'].entries()){
     if(!/^[A-Za-z0-9_-]{32}$/.test(credentials[login]||''))throw Error('Invalid password')
     const hash=await require('argon2').hash(credentials[login])
     const id=['DM-01','CR-01','SR-01','CT-01'][index]
     await db.query('INSERT INTO staff(staff_id,login,role,password_hash,mfa_enabled) VALUES($1,$2,$3,$4,false)',[id,login,roles[index],hash])
    }
    await db.query('COMMIT')
   }catch(e){await db.query('ROLLBACK');throw e}
  }else if(process.argv[2]==='staff'){
   const [id,login,role]=process.argv.slice(3)
   if(!/^[A-Z]{2}-\d{2}$/.test(id||'')||!login||login.length>100||!roles.includes(role))throw Error('Expected ID, login, role')
   const password=crypto.randomBytes(18).toString('base64url')
   const hash=await require('argon2').hash(password)
   await db.query('INSERT INTO staff(staff_id,login,role,password_hash,mfa_enabled) VALUES($1,$2,$3,$4,false)',[id,login,role,hash])
   console.log('Local staff account created. Password shown once:',password)
  }else throw Error('Use migrate or staff')
 }finally{await db.end()}
}
if(require.main===module)main().catch(e=>{console.error(e.code||e.name);process.exitCode=1})
module.exports={adminClient}
