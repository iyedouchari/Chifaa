'use strict'
const fs = require('node:fs')
const argon = require('argon2')
const request = require('supertest')
const assert = require('node:assert/strict')
const {randomInt} = require('node:crypto')
const {adminClient} = require('./admin')
const {loadConfig} = require('./src/config')
const {createPool} = require('./src/db')
const {createApp} = require('./src/app')
const {OtpStore} = require('./src/modules/auth/otp')
const {CONSENT_VERSION:version} = require('./src/modules/consents/texts')
const {normalizePhone,hashPhone,decryptIdentity} = require('./src/utils/identity')

const accounts = [
  ['EQ-A','equipe.admin','Admin','admin'],
  ['DEMO-D','equipe.data','Data steward','data'],
  ['DEMO-C','equipe.clinique','Clinical reviewer','clinical'],
  ['DEMO-S','equipe.securite','Safety reviewer','safety'],
  ['DEMO-E','equipe.contenu','Content team','content']
]
async function staff(passwords) {
  const db = adminClient()
  await db.connect()
  try {
    await db.query('BEGIN')
    for (const [id,login,role] of accounts) {
      assert.match(passwords[login],/^[\w-]{24}$/)
      const hash = await argon.hash(passwords[login])
      await db.query(`INSERT INTO staff(staff_id,login,role,password_hash,mfa_enabled,active)
        VALUES($1,$2,$3,$4,false,true) ON CONFLICT DO NOTHING`,[id,login,role,hash])
      const {rows:[row]} = await db.query('SELECT * FROM staff WHERE staff_id=$1 AND login=$2 AND role=$3',[id,login,role])
      assert.ok(row?.active && !row.mfa_enabled && await argon.verify(row.password_hash,passwords[login]))
    }
    await db.query('COMMIT')
  } catch(e) {
    await db.query('ROLLBACK')
    throw e
  } finally { await db.end() }
}

// Public contact pages only. No simulated visit or telephone validation.
const providers=[
  ['Institut Salah Azaiez','Oncology','TN-11','Avenue 9 Avril, Bab Saadoun, 1006 Tunis','+21671150740','https://www.institutsalahazaiez.com/contact.php'],
  ['ATAMCS · Association d’assistance aux malades du cancer du sein','Peers','TN-12','Cité Entilak, immeuble 24, Menzah 6, Ariana 2091','+21671750484','https://www.atamcs.tn/?page=contact'],
  ['Centre médical Ibn Khaldoun','Oncology','TN-51','Avenue de la Liberté, 4011 Hammam Sousse','+21673363500','https://www.radiotherapie-tunisie.tn/contact.php'],
  ['Société tunisienne de psycho-oncologie','Psychological','TN-11','Centre Urbain Nord, Le Cercle des Bureaux, B5-3, Tunis · contact@stpo.org.tn',null,'https://stpo.org.tn/contact']
]
async function seedDirectory(){
  const db=adminClient()
  await db.connect()
  try{
    await db.query('BEGIN')
    await db.query('LOCK TABLE organisations IN SHARE ROW EXCLUSIVE MODE')
    for(const [name,type,region,address,phone,url] of providers){
      const {rows:[entry]}=await db.query(`INSERT INTO organisations(org_name,service_type,governorate,address,contact_phone,cost,verified_date)
        SELECT $1::varchar(200),$2,$3::governorate_code,$4,$5,'Unknown',CURRENT_DATE WHERE NOT EXISTS
        (SELECT 1 FROM organisations WHERE org_name=$1::varchar(200) AND governorate=$3::governorate_code) RETURNING org_id`,
        [name,type,region,address+'\n'+url,phone])
      if(entry)await db.query("INSERT INTO organisation_languages(org_id,language) VALUES($1,'French')",[entry.org_id])
    }
    await db.query('COMMIT')
  }catch(e){await db.query('ROLLBACK');throw e}
  finally{await db.end()}
}

async function main(){
  const config=loadConfig(require('dotenv').parse(fs.readFileSync('.env')))
  const url=new URL(config.databaseUrl)
  assert.ok(config.demoOtp && config.nodeEnv==='development' && url.hostname==='127.0.0.1' && url.pathname==='/chifaa')
  const passwords=JSON.parse(fs.readFileSync(0,'utf8').replace(/^\uFEFF/,''))
  await staff(passwords)
  const pool=createPool(config)
  try {
    let code
    function restart(){
      const otpStore=new OtpStore({key:config.phoneHashKey,deliver:(_,value)=>{code=value}})
      return request(createApp({pool,config,otpStore}))
    }
    let app=restart()
    const tokens={}
    const post=(path,body,status=200)=>app.post('/api/v1'+path).send(body).expect(status).then(r=>r.body)
    async function call(as,method,path,body,status=200){
      const r=await app[method]('/api/v1'+path).set('Authorization','Bearer '+tokens[as]).send(body)
      if(r.status!==status)throw Error(method+' '+path.replace(/[0-9a-f-]{32,}/g,'id')+' '+r.status+' '+r.body.error?.code)
      return r.body
    }
    async function connectStaff(){
      for(const [,login,,section] of accounts){
        const auth=await post('/staff/login',{login,password:passwords[login]})
        tokens[section]=auth.access_token
        assert.equal(auth.section,section)
        await call(section,'get','/staff/sections/'+section)
        await call(section,'get','/staff/sections/'+(section==='data'?'content':'data'),undefined,403)
        console.log(login,'OK')
      }
    }
    await connectStaff()
    async function login(phone){
      const {challenge_id}=await post('/auth/otp/request',{phone,age_confirmed_18plus:true})
      return post('/auth/otp/verify',{challenge_id,code})
    }
    const phone='50534992'
    const hash=hashPhone(normalizePhone(phone),config.phoneHashKey)
    const identity=async()=> (await pool.query('SELECT * FROM identities WHERE phone_hash=$1',[hash])).rows[0]
    const current=await identity()
    if(current && current.user_pid!==process.env.CHIFAA_CONFIRMED_DEMO_PID){
      assert.ok(current.display_name_enc && decryptIdentity(current.display_name_enc,config.encryptionKey)==='Farah Selmi','Unrecognized existing identity')
    }
    const profile={age_band:'30–39',governorate:'TN-11',preferred_language:'French',display_name:'Farah Selmi'}
    async function register(auth, data, survey){
      return post('/auth/register',{
        registration_ticket:auth.registration_ticket,age_confirmed_18plus:true,consent_version:version,
        consents:{service:true,health:true,survey},profile:data
      },201)
    }
    if (process.env.CHIFAA_DEMO_CHECK==='1'){
      const disposable='0000'+String(randomInt(1000,10000))
      const digest=hashPhone(normalizePhone(disposable),config.phoneHashKey)
      const check=async()=>pool.query('SELECT * FROM identities WHERE phone_hash=$1',[digest])
      assert.equal((await check()).rowCount,0)
      const ticket=await login(disposable)
      assert.ok(ticket.registration_ticket)
      const created=await register(ticket,{...profile,display_name:'Demo A'},true)
      const tempId=created.user.user_pid
      assert.notEqual(tempId,current?.user_pid)
      const [record]=(await check()).rows
      assert.equal(record.user_pid,tempId)
      assert.equal(decryptIdentity(record.phone_number_enc,config.encryptionKey),normalizePhone(disposable))
      assert.equal(decryptIdentity(record.display_name_enc,config.encryptionKey),'Demo A')
      tokens.test=created.access_token
      const api=(method,path,body,status)=>call('test',method,path,body,status)
      assert.equal((await api('get','/consents')).consents.filter(r=>r.consent_status==='Given').length,3)
      await api('put','/users/me',{...profile,display_name:'Demo B',preferred_language:'MSA'})
      await api('post','/health-space/checkins',{date:'2025-04-04',effects:['Pain']},201)
      await api('post','/auth/logout',{})
      await api('get','/users/me',undefined,401)
      app=restart()
      await connectStaff()
      tokens.test=(await login(disposable)).access_token
      assert.equal((await check()).rowCount,1)
      const refreshed=await api('get','/users/me')
      assert.equal(refreshed.user_pid,tempId)
      assert.equal(refreshed.display_name,'Demo B')
      assert.equal(refreshed.preferred_language,'MSA')
      assert.deepEqual((await api('get','/health-space')).history[0].effects,['Pain'])
      await api('put','/consents/Health%20data',{given:false,version})
      await api('get','/health-space',undefined,403)
      await api('post','/chat',{},403)
      const deletion=await api('post','/me/deletion',{record_type:'Deletion request'})
      const path='/staff/deletions/'+deletion.request_id
      assert.equal((await call('data','get',path+'/consents')).items.length,3)
      const purpose={purpose:'Verify deletion request'}
      await call('clinical','post',path+'/identity',purpose,403)
      await call('data','post',path+'/identity',{},400)
      const detail=await call('data','post',path+'/identity',purpose)
      assert.deepEqual(detail,{display_name:'Demo B',phone_suffix:disposable.slice(-2)})
      assert.equal((await check()).rows[0].user_pid,tempId)
      await call('data','post',path+'/close',{delete_account:true,outcome:'Compte fictif de recette supprimé'})
      await call('data','post',path+'/identity',purpose,404)
      const logDb=adminClient()
      await logDb.connect()
      const logged=await logDb.query("SELECT count(*) AS n FROM access_log WHERE table_name='identities' AND record_ref=$1 AND purpose='Support'",[deletion.request_id]).finally(()=>logDb.end())
      assert.equal(Number(logged.rows[0].n),1)
      assert.equal((await check()).rowCount,0)
      assert.equal((await pool.query('SELECT user_pid FROM users WHERE user_pid=$1',[tempId])).rowCount,0)
      await api('get','/users/me',undefined,401)
      assert.equal((await identity())?.user_pid,current?.user_pid)
      console.log('Inscription, reconnexion, retrait et suppression du compte distinct OK')
      return
    }
    const auth=await login(phone)
    const patient=auth.access_token?auth:await register(auth,profile,false)
    tokens.me=patient.access_token
    const get=path=>call('me','get',path)
    const put=(path,body)=>call('me','put',path,body)
    const create=(path,body)=>call('me','post',path,body,201)
    const decisions=(await get('/consents')).consents
    for(const purpose of ['Service use','Health data']){
      const given=decisions.some(c=>c.consent_purpose===purpose &&
        c.consent_status==='Given' && c.consent_version===version)
      assert.ok(given,'Review service and health consent in the application')
    }
    const user=await get('/users/me')
    assert.equal(user.user_pid,(await identity()).user_pid)
    if(!user.display_name)await put('/users/me',profile)
    const id=user.user_pid
    const exported=await get('/me/export')
    assert.equal(exported.profile.display_name,(await get('/users/me')).display_name)
    assert.equal((await identity()).user_pid,id)
    const before=await get('/health-space')
    if(!before.profile.care_phase)await put('/health-space/profile',{
      ...before.profile,cancer_type:'Breast',care_phase:'Follow-up',diagnosis_year:2024,
      treatments:['Surgery','Radiotherapy'],fertility_info_interest:true
    })
    for(const [date,effects] of [['2025-03-10',['Fatigue','Pain']],['2025-03-17',['Nausea']],['2025-03-24',['Fatigue','Sleep problems']],['2025-03-31',['Pain']]]){
      if(!before.history.some(h=>h.date===date))await create('/health-space/checkins',{date,effects})
    }
    const today=new Date().toISOString().slice(0,10)
    const expiry_date=(Number(today.slice(0,4))+2)+'-12-31'
    const questions=['Carnetrose','Atelierlilas','Reperebleu']
    const guides=[
      ["Fatigue","Mieux décrire la fatigue","À quel moment la fatigue apparaît-elle ? Notez la date, ce qui vous demande un effort et les activités que vous avez dû interrompre. Apportez ces observations à votre prochaine consultation.","Institut national du cancer · https://www.cancer.fr/personnes-malades/parcours-de-soins/effets-indesirables/fatigue/prendre-en-charge"],
      ["Nutrition","Mes questions sur l’alimentation","Préparez votre rendez-vous : quels aliments sont difficiles à manger ? Mon appétit a-t-il changé ? À qui demander un rendez-vous diététique ?"],
      ["Fertilité","Fertilité : questions à poser","Quelles questions poser avant le traitement ? Qui peut répondre à mes questions sur la fertilité ? Quand organiser un rendez-vous dédié ?"],
      ["Parcours","Préparer ma consultation","Rassemblez la date du rendez-vous et vos questions. Dans Mon espace santé, ouvrez Historique pour retrouver vos bilans. Notez les points à aborder avec votre équipe."],
      ["Soutien","Trouver un groupe de soutien","Dans Annuaire, choisissez Entraide puis votre gouvernorat. Demandez à l’association les horaires, les langues et les éventuels frais avant de vous déplacer."],
      ["Sommeil","Mon carnet de sommeil","Pour discuter de vos nuits, notez les heures de coucher et de réveil, les interruptions et votre ressenti au réveil. Les bilans permettent de suivre vos observations dans le temps."],
      ["التعب","كيف أصف التعب؟","متى تشعرين بالتعب؟ سجلي التاريخ والأنشطة التي يصعب عليك القيام بها والأسئلة التي تريدين طرحها على فريق الرعاية.",null,"MSA"],
      ["الخصوبة","أسئلة حول الخصوبة","ما الأسئلة التي أريد طرحها قبل العلاج؟ من يمكنه الإجابة عن أسئلتي حول الخصوبة؟ ومتى يمكنني تحديد موعد؟",null,"MSA"]
    ]
    for(const [topic,title,content_text,reference,language='French'] of guides){
      const all=(await call('content','get','/staff/knowledge')).items
      let row=all.find(x=>x.title===title)
      const article={title,topic,content_text,language,source_type:'Atelier',
        source_reference:reference||'CHIFAA · Atelier de préparation à la consultation',
        evidence_level:'Low',local_applicability:'Applies',expiry_date,content_version:'v1.0'}
      const base='/staff/knowledge/'
      if(!row)row=await call('content','post',base+'create',article,201)
      const path=base+row.content_id+'/'
      if(!row.approval_status || row.approval_status==='Draft'){
        if(!row.submitted_at){
          await call('content','post',path+'edit',article)
          await call('content','post',path+'submit',{})
        }
        await call('clinical','post',path+'approve',{review_date:today,expiry_date})
      }
      assert.equal((await get('/library/'+row.content_id)).title,title)
    }
    await seedDirectory()
    const contacts=(await get('/directory')).items
    for(const [name] of providers)assert.ok(contacts.some(o=>o.org_name===name))
    for(const question of [...questions,'TEST_DETRESSE']){
      const message_text=question
      const sessions=(await get('/chat')).items
      if(sessions.some(s=>s.messages.some(m=>m.message_text===message_text)))continue
      const {session_id}=await create('/chat',{})
      const base='/chat/'+session_id
      const reply=(await create(base+'/messages',{message_text})).items.find(s=>s.session_id===session_id).messages.at(-1)
      if(question==='TEST_DETRESSE')assert.ok(reply.distress_flag)
      else {
        assert.ok(reply.content_id)
        await put(base+'/rating',{message_id:reply.message_id,user_feedback:4})
      }
    }
    const alerts=(await call('safety','get','/staff/safety')).items
    const {rows:[event]}=await pool.query('SELECT event_id FROM safety_events WHERE user_pid=$1',[id])
    assert.ok(event && alerts.some(row=>row.event_id===event.event_id))
    const reviewed=(await call('clinical','get','/staff/knowledge')).items
    assert.ok(reviewed.some(row=>row.rating_count && questions.some(topic=>row.title.startsWith(topic))))
    await call('me','post','/auth/logout',{},200)
    await call('me','get','/users/me',undefined,401)
    app=restart()
    tokens.me=(await login(phone)).access_token
    const saved=await get('/users/me')
    assert.equal(saved.user_pid,id)
    const enc=await identity()
    assert.equal(decryptIdentity(enc.phone_number_enc,config.encryptionKey),normalizePhone(phone))
    assert.equal(decryptIdentity(enc.display_name_enc,config.encryptionKey),saved.display_name)
    const journey=(await get('/health-space')).profile
    assert.ok(journey.care_phase && journey.treatments.length && typeof journey.fertility_info_interest==='boolean')
    const {rows:[counts]}=await pool.query(`SELECT
      (SELECT count(*) FROM users WHERE user_pid=$1) patients,
      (SELECT count(*) FROM identities WHERE user_pid=$1) identities,
      (SELECT count(*) FROM consents WHERE user_pid=$1) decisions,
      (SELECT count(*) FROM safety_events WHERE user_pid=$1) alerts,
      (SELECT count(*) FROM messages JOIN chat_sessions USING(session_id) WHERE user_pid=$1 AND user_feedback IS NOT NULL) ratings`,[id])
    assert.equal(Number(counts.patients),1)
    assert.equal(Number(counts.identities),1)
    assert.ok(Number(counts.decisions)>=3 && Number(counts.alerts)>=1 && Number(counts.ratings)>=3)
    console.log('Profil relu, bilans',(await get('/health-space')).history.length,
      'sessions',(await get('/chat')).items.length,'fiches',(await get('/library')).items.length,'services',(await get('/directory')).items.length)
  } finally { await pool.end() }
}
main().catch(e=>{console.error(e.code||e.name,e.message.match(/^(get|post|put) /)?.input||"",e.stack.split('\n').find(l=>l.includes('demo-local.js')));process.exitCode=1})
