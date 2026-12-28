const {test}=require('node:test')
const assert=require('node:assert/strict')
const request=require('supertest')
const {randomBytes}=require('node:crypto')
const argon=require('argon2')
const {isolated}=require('./rollback')
const {createApp}=require('../src/app')
const {createAuth}=require('../src/middleware/authenticate')
const {CONSENT_VERSION:version}=require('../src/modules/consents/texts')
const cfg={skip:!process.env.CHIFAA_ROLLBACK}
async function fixture(t){
 const {db,pool}=await isolated({appRole:false})
 t.after(()=>pool.end())
 const config={jwtSecret:randomBytes(32),encryptionKey:randomBytes(32),nodeEnv:'development'}
 const app=request(createApp({pool,config}))
 const password='test-local'
 const hash=await argon.hash(password)
 const tokens={}
 for(const [login,role] of Object.entries({clinical:'Clinical reviewer',content:'Content team',safety:'Safety reviewer',data:'Data steward'})){
  await db.query('INSERT INTO staff(staff_id,login,role,password_hash,mfa_enabled) VALUES($1,$1,$2,$3,false)',[login,role,hash])
  tokens[login]=(await app.post('/api/v1/staff/login').send({login,password}).expect(200)).body.access_token
 }
 await db.query('SET LOCAL ROLE chifaa_app')
 const {issueAccessToken}=createAuth(config)
 function call(as,method,path,body){
  const req=app[method]('/api/v1'+path).set('Authorization','Bearer '+tokens[as])
  return body?req.send(body):req
 }
 for(const key of ['one','two']){
  const {rows:[user]}=await db.query("INSERT INTO users(age_band,governorate,preferred_language,age_confirmed_18plus) VALUES('30–39','TN-11','French',true) RETURNING user_pid")
  tokens[key]=issueAccessToken(user.user_pid)
  for(const purpose of ['Service','Health'])await call(key,'put','/consents/'+purpose+(purpose==='Service'?'%20use':'%20data'),{version,given:true}).expect(200)
 }
 return {call,db,config}
}
const article={title:'Carnet de visite',topic:'Accompagnement',content_text:'Exemple fictif',language:'French',source_type:'Test',source_reference:'Université',evidence_level:'Low',local_applicability:'Applies',expiry_date:'2099-01-01',content_version:'v1.0'}
const review={review_date:'2024-01-01',expiry_date:'2099-01-01'}
async function publish(call){
 const base='/staff/knowledge/'
 const id=(await call('content','post',base+'create',article).expect(201)).body.content_id
 const path=base+id+'/'
 await call('content','post',path+'edit',article).expect(200)
 await call('clinical','post',path+'approve',review).expect(409)
 await call('content','post',path+'submit',{}).expect(200)
 await call('content','post',path+'approve',review).expect(403)
 await call('one','get','/knowledge/'+id).expect(404)
 await call('clinical','post',path+'approve',review).expect(200)
 return id
}
test('B2 / M4 publication, recherche, révision et retrait',cfg,async t=>{
 const {call,db}=await fixture(t)
 const id=await publish(call)
 const {items}= (await call('one','get','/library?q=carnet&language=French').expect(200)).body
 assert.equal(items.length,1)
 assert.equal(items[0].approval_status,'Clinically approved')
 assert.equal(items[0].content_id,id)
 const sheet=async key=>(await db.query('SELECT approval_status,clinical_reviewer,superseded_by FROM kb_items WHERE content_id=$1',[key])).rows[0]
 assert.equal((await sheet(id)).clinical_reviewer,'clinical')
 assert.match(items[0].expiry_date,/^\d{4}-\d{2}-\d{2}/)
 await call('content','post','/staff/knowledge/'+id+'/edit',article).expect(409)
 const next=(await call('content','post','/staff/knowledge/'+id+'/version',{...article,content_version:'v1.1'}).expect(201)).body.content_id
 await call('one','get','/knowledge/'+id).expect(200)
 await call('content','post','/staff/knowledge/'+next+'/submit',{}).expect(200)
 await call('clinical','post','/staff/knowledge/'+next+'/approve',review).expect(200)
 assert.equal((await sheet(id)).superseded_by,next)
 await call('one','get','/knowledge/'+id).expect(404)
 await call('clinical','post','/staff/knowledge/'+next+'/retire',{}).expect(200)
 assert.equal((await sheet(next)).approval_status,'Retired')
 assert.equal((await call('one','get','/knowledge').expect(200)).body.items.length,0)
})
test('M4 exclusion des articles expirés de la liste et du détail',cfg,async t=>{
 const {call,db}=await fixture(t)
 const id=await publish(call)
 await db.query('UPDATE kb_items SET review_date=current_date-30, expiry_date=current_date-1 WHERE content_id=$1',[id])
 assert.deepEqual((await call('one','get','/library').expect(200)).body.items,[])
 await call('one','get','/library/'+id).expect(404)
})
test('B4 / M6 annuaire, vérification, langues et permissions',cfg,async t=>{
 const {call,db}=await fixture(t)
 const data={org_name:'Test',service_type:'Peers',governorate:'TN-11',address:'Test',contact_phone:'00000000',languages:['French','MSA'],cost:'Free',verified_date:'2020-01-01',verification_method:'Site visit'}
 const base='/staff/directory/'
 await call('one','post',base+'create',data).expect(401)
 await call('clinical','post',base+'create',data).expect(403)
 await call('content','post',base+'create',{...data,governorate:'TN-99'}).expect(400)
 const id=(await call('content','post',base+'create',data).expect(201)).body.org_id
 const item=(await call('one','get','/directory/'+id).expect(200)).body
 assert.equal(item.verified_date,'2020-01-01');assert.equal(item.overdue,true);assert.equal(item.phone_validated,false)
 await call('content','post',base+id+'/edit',{...data,languages:['French']}).expect(200)
 await call('content','post',base+id+'/verify',{verification_method:'Site visit'}).expect(200)
 const updated=(await call('one','get','/directory?service_type=Peers&governorate=TN-11').expect(200)).body.items[0]
 assert.equal(updated.overdue,false);assert.deepEqual(updated.languages,['French'])
 const org=await db.query('SELECT verified_date=CURRENT_DATE AS current FROM organisations WHERE org_id=$1',[id])
 assert.equal(org.rows[0].current,true)
 assert.deepEqual((await db.query('SELECT language FROM organisation_languages WHERE org_id=$1',[id])).rows,[{language:'French'}])
})
test('M5 / B3 propriété, source, note, priorité détresse et suivi',cfg,async t=>{
 const {call,db}=await fixture(t)
 const id=await publish(call)
 const session=(await call('one','post','/chat',{}).expect(201)).body.items[0].session_id
 const base='/chat/'+session
 const send=async message_text=>(await call('one','post',base+'/messages',{message_text}).expect(201)).body.items[0].messages.at(-1)
 await call('two','post',base+'/messages',{message_text:'visite'}).expect(404)
 const msg=await send('Carnet')
 assert.equal(msg.content_id,id)
 const rating={message_id:msg.message_id,user_feedback:5}
 await call('two','put',base+'/rating',rating).expect(404)
 await call('one','put',base+'/rating',{...rating,user_feedback:6}).expect(400)
 await call('one','put',base+'/rating',rating).expect(200)
 const sheets=async role=>(await call(role,'get','/staff/knowledge').expect(200)).body.items.find(r=>r.content_id===id)
 assert.equal((await sheets('clinical')).rating_count,1)
 assert.equal(Number((await sheets('clinical')).rating_mean),5)
 assert.equal((await sheets('content')).rating_count,undefined)
 await call('one','get','/staff/reviews').expect(401)
 for(const who of ['data','safety','content']){
  await call(who,'get','/staff/reviews').expect(403)
  await call(who,'post','/staff/reviews/'+id+'/evaluate',{decision:'Suitable'}).expect(403)
 }
 await call('clinical','get','/staff/safety/reviewers').expect(403)
 assert.deepEqual((await call('safety','get','/staff/safety/reviewers').expect(200)).body.items,[{staff_id:'safety'}])
 const responses=async()=> (await call('clinical','get','/staff/reviews').expect(200)).body.items
 const [response]=await responses()
 assert.equal(response.content_id,id)
 assert.equal(response.uses,1)
 assert.equal(response.decision,null)
 for(const key of ['user_pid','session_id','message_id','message_text','staff_id'])assert.ok(!(key in response))
 const evaluation='/staff/reviews/'+id+'/evaluate'
 await call('clinical','post',evaluation,{decision:'Suitable',staff_id:'other'}).expect(400)
 await call('clinical','post',evaluation,{decision:'Revise'}).expect(200)
 assert.equal((await responses())[0].decision,'Revise')
 await call('clinical','post',evaluation,{decision:'Suitable'}).expect(200)
 assert.equal((await responses())[0].decision,'Suitable')
 const recorded=await db.query('SELECT staff_id,decision FROM clinical_reviews WHERE content_id=$1',[id])
 assert.deepEqual(recorded.rows,[{staff_id:'clinical',decision:'Suitable'}])
 assert.equal((await db.query('SELECT user_feedback FROM messages WHERE message_id=$1',[msg.message_id])).rows[0].user_feedback,5)
 assert.match((await send('inconnu')).message_text,/annuaire/)
 assert.match((await send('dose carnet')).message_text,/diagnostic/)
 assert.equal((await send('TEST_DETRESSE dose carnet')).distress_flag,true)
 const alert=(await call('safety','get','/staff/safety').expect(200)).body.items[0]
 assert.ok(alert.event_id&&!alert.user_pid&&!alert.session_id)
 const path='/staff/safety/'+alert.event_id+'/update'
 const update=event_status=>call('safety','post',path,{reviewer_id:'safety',event_status,action_taken:'Resource shared',referral_outcome:'Unknown'})
 await update('Closed').expect(409)
 await update('In progress').expect(200)
 await update('Resolved').expect(200)
 assert.ok((await update('Closed').expect(200)).body.resolved_at)
 const savedEvent=await db.query('SELECT reviewer_id,event_status,action_taken,resolved_at FROM safety_events WHERE event_id=$1',[alert.event_id])
 assert.equal(savedEvent.rows[0].reviewer_id,'safety')
 assert.equal(savedEvent.rows[0].event_status,'Closed')
 assert.ok(savedEvent.rows[0].action_taken && savedEvent.rows[0].resolved_at)
 await call('clinical','post','/staff/knowledge/'+id+'/retire',{}).expect(200)
 assert.deepEqual(await responses(),[])
 await call('clinical','post',evaluation,{decision:'Suitable'}).expect(404)
 const history=(await call('one','get','/chat').expect(200)).body.items[0].messages
 assert.equal(history[1].user_feedback,5);assert.equal(history[1].content_id,null)
 await call('one','put','/consents/Health%20data',{version,given:false}).expect(200)
 await call('one','get','/chat').expect(403)
 assert.equal((await call('one','get','/me/export').expect(200)).body.chats,undefined)
})
test('M7 export privé, clôture, suppression effective et preuves dissociées',cfg,async t=>{
 const {call,db,config}=await fixture(t)
 await call('one','post','/chat',{}).expect(201)
 const result=(await call('one','get','/me/export').expect(200)).body
 assert.equal(result.chats.length,1);assert.ok(!JSON.stringify(result).includes('phone'))
 assert.equal((await call('two','get','/me/export').expect(200)).body.chats.length,0)
 const request=async()=>(await call('one','post','/me/deletion',{record_type:'Deletion request'}).expect(200)).body.request_id
 const id=await request()
 assert.equal(id,await request())
 const history='/staff/deletions/'+id+'/consents'
 const {encryptIdentity,hashPhone}=require('../src/utils/identity')
 const number='+21600000074'
 await db.query(`INSERT INTO identities(user_pid,phone_number_enc,phone_hash,display_name_enc)
    SELECT user_pid,$2,$3,$4 FROM data_requests WHERE request_id=$1`,
   [id,encryptIdentity(number,config.encryptionKey),hashPhone(number,randomBytes(32)),encryptIdentity('Nour',config.encryptionKey)])
 const identityPath='/staff/deletions/'+id+'/identity'
 const purpose={purpose:'Verify deletion request'}
 await call('clinical','post',identityPath,purpose).expect(403)
 await call('data','post',identityPath,{}).expect(400)
 const masked=(await call('data','post',identityPath,purpose).expect(200)).body
 assert.deepEqual(masked,{phone_suffix:'74',display_name:'Nour'})
 await call('clinical','get',history).expect(403)
 assert.equal((await call('data','get',history).expect(200)).body.items.length,2)
 const path='/staff/deletions/'+id+'/close'
 const body={outcome:'Suppression confirmée',delete_account:true}
 await call('content','post',path,body).expect(403)
 await call('data','post',path,body).expect(200)
 await call('data','post',path,body).expect(409)
 await call('data','get',history).expect(404)
 await call('data','post',identityPath,purpose).expect(404)
 await call('one','get','/consents').expect(401)
 await call('two','get','/users/me').expect(200)
 assert.equal((await db.query('SELECT user_pid FROM data_requests WHERE request_id=$1',[id])).rows[0].user_pid,null)
 const closed=await db.query('SELECT closed_at,handled_by,outcome FROM data_requests WHERE request_id=$1',[id])
 assert.ok(closed.rows[0].closed_at)
 assert.equal(closed.rows[0].handled_by,'data')
 assert.equal(closed.rows[0].outcome,body.outcome)
 assert.equal((await db.query('SELECT count(*)::int AS total FROM identities')).rows[0].total,0)
 assert.equal((await db.query('SELECT * FROM chat_sessions')).rowCount,0)
 assert.equal((await db.query('SELECT * FROM consents WHERE user_pid IS NULL')).rowCount,2)
})
test('M5 ouverture de la conversation réellement créée',cfg,async t=>{
 const {call}=await fixture(t)
 const create=async()=>(await call('one','post','/chat',{}).expect(201)).body
 const first=await create()
 const second=await create()
 assert.notEqual(first.session_id,second.session_id)
 assert.deepEqual(new Set(second.items.map(r=>r.session_id)),new Set([first.session_id,second.session_id]))
})

test('M5 FAQ, variantes, détresse prioritaire et notation modifiable',cfg,async t=>{
 const {call,db}=await fixture(t)
 const {policy,matchFaq,normalize}=require('../src/modules/chat/policy')
 const respond=policy({nodeEnv:'development'})
 const {rows}=await db.query('SELECT * FROM chat_faq')
 assert.equal(rows.length,41)
 const fallback=rows.find(row=>row.kind==='fallback')
 for(const row of rows){
  const res=await respond(db,row.question)
  assert.equal(matchFaq(rows,normalize(row.question))?.row.id ?? fallback.id,row.id)
  if(row.kind==='faq')assert.notEqual(res.reply,row.answer)
  else assert.ok(res.reply.startsWith(row.answer),String(row.id))
  assert.equal(res.alert?.severity||null,row.demo_severity)
 }
 for(const [text,id] of [['Bonjour, CHIMIO ?',10],['epuisement',18],['Je cherche un psy',31],['aide financiere',32],['prothese',33],['grossesse',25],['inconnu',58]]){
  assert.equal(matchFaq(rows,normalize(text))?.row.id ?? fallback.id,id)
 }
 assert.match((await respond(db,'dose de chimio')).reply,/diagnostic/)
 const session=(await call('one','post','/chat',{}).expect(201)).body.session_id
 const path='/chat/'+session
 const answer=(await call('one','post',path+'/messages',{message_text:'Bonjour, je veux me faire du mal, chimio'}).expect(201)).body.items[0].messages.at(-1)
 assert.equal(answer.distress_flag,true)
 assert.equal((await call('safety','get','/staff/safety').expect(200)).body.items[0].severity,'Critical')
 for(const n of [5,2]){
  const updated=await call('one','put',path+'/rating',{message_id:answer.message_id,user_feedback:n}).expect(200)
  assert.equal(updated.body.items[0].messages.at(-1).user_feedback,n)
 }
})
