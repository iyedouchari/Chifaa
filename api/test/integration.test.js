'use strict';
const { test } = require('node:test');
const assert = require('node:assert/strict');
// Run only against a separate, disposable test DB with the 23-table schema installed.
test('HTTP registration, profile and consent enforcement with PostgreSQL', {
  skip: !process.env.CHIFAA_TEST_DATABASE_URL && !process.env.CHIFAA_ROLLBACK
}, async () => {
  const request = require('supertest');
  const crypto = require('node:crypto');
  const { Pool } = require('pg');
  const { createApp } = require('../src/app');
  const { OtpStore } = require('../src/modules/auth/otp');
  const pool = process.env.CHIFAA_ROLLBACK ? (await require('./rollback').isolated()).pool : new Pool({ connectionString: process.env.CHIFAA_TEST_DATABASE_URL });
  const config = { demoOtp: true, jwtSecret: crypto.randomBytes(32), encryptionKey: crypto.randomBytes(32), phoneHashKey: crypto.randomBytes(32) };
  let now=Date.now();
  const otp = new OtpStore({ now:()=>now, key: config.phoneHashKey, deliver() {}, codeFactory: () => '123456' });
  const app = request(createApp({ pool, config, otpStore: otp }));
  const phone = '+21600000000'; // never sent to a real SMS provider
  let userId;
  try {
    await app.get('/health/db').expect(200);
    await app.get('/api/v1/users/me').expect(401);
    await app.post('/api/v1/auth/otp/request').send({ phone, age_confirmed_18plus: false }).expect(400);
    const start = await app.post('/api/v1/auth/otp/request').send({ phone, age_confirmed_18plus: true }).expect(200);
    const verify = await app.post('/api/v1/auth/otp/verify').send({ challenge_id: start.body.challenge_id, code:'123456' }).expect(200);
    assert.equal(verify.body.status,'registration_required');
    const payload = { age_confirmed_18plus: true, registration_ticket: verify.body.registration_ticket, consent_version: 'v0.2',
      consents: { service:true, health:false, survey:false }, profile: { display_name:'Sara', age_band:'18–29', governorate:'TN-11', preferred_language:'French' } };
    const reg = await app.post('/api/v1/auth/register').send(payload).expect(201);
    userId = reg.body.user.user_pid;
    assert.ok(reg.body.access_token);
    const expired=require('jsonwebtoken').sign({role:'patient'},config.jwtSecret,{
      subject:userId,algorithm:'HS256',jwtid:crypto.randomUUID(),issuer:'chifaa-api',audience:'chifaa-mobile',expiresIn:-10
    });
    await app.get('/api/v1/users/me').set('Authorization','Bearer '+expired).expect(401);
    const bearer = 'Bearer ' + reg.body.access_token;
    assert.equal((await app.get('/api/v1/consents').set('Authorization',bearer).expect(200)).body.consents.filter(c=>c.consent_status==='Declined' && c.decided_at && !c.given_at).length,2);
    now+=61000;
    const again=await app.post('/api/v1/auth/otp/request').send({phone,age_confirmed_18plus:true}).expect(200);
    const login=await app.post('/api/v1/auth/otp/verify').send({challenge_id:again.body.challenge_id,code:'123456'}).expect(200);
    assert.equal(login.body.status,'authenticated');
    const me = () => app.get('/api/v1/users/me').set('Authorization','Bearer '+login.body.access_token).expect(200);
    assert.equal((await me()).body.display_name,'Sara');
    const {rows:[identity]} = await pool.query('SELECT display_name_enc FROM identities WHERE user_pid=$1',[userId]);
    assert.ok(!identity.display_name_enc.includes('Sara'));
    const base='/api/v1/health-space';
    const patient=r=>r.set('Authorization',bearer);
    await app.get(base).expect(401);
    await patient(app.get(base)).expect(403);
    await patient(app.put(base+'/profile')).send({treatments:[]}).expect(403);
    await patient(app.post(base+'/checkins')).send({date:'2025-02-01',effects:[]}).expect(403);
    const consent=given=>patient(app.put('/api/v1/consents/Health%20data')).send({given,version:'v0.2'}).expect(200);
    await consent(true);
    const form={cancer_type:'Other',treatments:['Surgery'],fertility_info_interest:false};
    await patient(app.put(base+'/profile')).send(form).expect(200);
    const updated=await patient(app.put(base+'/profile')).send({...form,treatments:['Immunotherapy']}).expect(200);
    assert.deepEqual(updated.body.profile.treatments,['Immunotherapy']);
    await patient(app.put(base+'/profile')).send({...form,user_pid:userId}).expect(400);
    const add=(date,effects=[])=>patient(app.post(base+'/checkins')).send({date,effects});
    await add('2025-02-30').expect(400);
    await add('2025-02-01',['unknown']).expect(400);
    await add('2025-02-02',['Fatigue','Pain']).expect(201);
    const checkins=await patient(app.get(base)).expect(200);
    assert.deepEqual(checkins.body.history[0].effects,['Fatigue','Pain']);
    await add('2025-02-01').expect(201);
    assert.deepEqual((await patient(app.get(base))).body.history.map(h=>h.date),['2025-02-01','2025-02-02']);
    await consent(false);
    await patient(app.get(base)).expect(403);
    await add('2025-02-01').expect(403);
    await patient(app.put(base+'/profile')).send(form).expect(403);
    await patient(app.get('/api/v1/staff/sections/data')).expect(401);
    assert.equal((await app.get('/api/v1/users/me').set('Authorization',bearer).expect(200)).body.user_pid,userId);
    const update = await app.put('/api/v1/users/me').set('Authorization',bearer).send({ ...payload.profile, display_name:'سارة', governorate:'TN-12' }).expect(200);
    assert.equal((await me()).body.display_name,'سارة');
    assert.equal(update.body.governorate,'TN-12');
    await patient(app.put('/api/v1/users/me')).send({...payload.profile,display_name:'a'.repeat(65)}).expect(400);
    await patient(app.put('/api/v1/users/me')).send({...payload.profile,display_name:'   '}).expect(200);
    assert.equal((await me()).body.display_name,undefined);
    await app.put('/api/v1/consents/Service%20use').set('Authorization',bearer).send({ given:false, version:'v0.2' }).expect(200);
    await app.get('/api/v1/users/me').set('Authorization',bearer).expect(403);
    await app.put('/api/v1/consents/Service%20use').set('Authorization',bearer).send({ given:true, version:'v0.2' }).expect(200);
    await app.get('/api/v1/users/me').set('Authorization',bearer).expect(200);
    await app.post('/api/v1/auth/register').send(payload).expect(400);
    await patient(app.post('/api/v1/auth/logout')).expect(200);
    await patient(app.get('/api/v1/users/me')).expect(401);
  } finally {
    if (userId) { await pool.query('DELETE FROM users WHERE user_pid=$1',[userId]); }
    await pool.end();
  }
});

test('Connexion et inscription : erreur, expiration, doublon et nouvelle session', {
  skip: !process.env.CHIFAA_ROLLBACK
}, async () => {
  const request = require('supertest');
  const crypto = require('node:crypto');
  const { createApp } = require('../src/app');
  const { OtpStore } = require('../src/modules/auth/otp');
  const pool = (await require('./rollback').isolated()).pool
  const config = { demoOtp: true, jwtSecret: crypto.randomBytes(32), encryptionKey: crypto.randomBytes(32), phoneHashKey: crypto.randomBytes(32) };
  let now=Date.now();
  const otp = new OtpStore({ now:()=>now, key: config.phoneHashKey, deliver() {}, codeFactory: () => '123456' });
  const app = request(createApp({ pool, config, otpStore: otp }));
  const phone = '+21600000000'; // never sent to a real SMS provider
  let userId;
  try {
    await app.get('/health/db').expect(200);
    await app.get('/api/v1/users/me').expect(401);
    await app.post('/api/v1/auth/otp/request').send({ phone, age_confirmed_18plus: false }).expect(400);
    const begin = () => app.post('/api/v1/auth/otp/request').send({ phone, age_confirmed_18plus: true });
    const verify = (challenge,code='123456') => app.post('/api/v1/auth/otp/verify').send({challenge_id:challenge.body.challenge_id,code})
    const submit = body => app.post('/api/v1/auth/register').send(body)
    const firstChallenge=await begin().expect(200)
    await begin().expect(429)
    await verify(firstChallenge,'123').expect(400)
    await verify(firstChallenge,'999999').expect(400)
    const first=(await verify(firstChallenge).expect(200)).body
    assert.equal(first.status,'registration_required')
    assert.equal(first.access_token,undefined)
    await verify(firstChallenge).expect(400)
    const payload = { age_confirmed_18plus: true, registration_ticket: first.registration_ticket, consent_version: 'v0.2',
      consents: { service:true, health:false, survey:false }, profile: { display_name:'Sara', age_band:'18–29', governorate:'TN-11', preferred_language:'French' } };

    now+=61000
    const second=(await verify(await begin().expect(200)).expect(200)).body
    await submit({...payload,age_confirmed_18plus:false}).expect(400)
    await submit({...payload,consents:{...payload.consents,service:false}}).expect(400)
    await submit({...payload,profile:{...payload.profile,governorate:'XX'}}).expect(400)
    const created=(await submit(payload).expect(201)).body
    userId=created.user.user_pid
    await submit(payload).expect(400)
    const duplicate=await submit({...payload,registration_ticket:second.registration_ticket}).expect(409)
    assert.equal(duplicate.body.error.code,'ACCOUNT_ALREADY_EXISTS')
    assert.equal((await pool.query('SELECT * FROM users')).rowCount,1)
    assert.equal((await pool.query('SELECT * FROM consents')).rowCount,3)
    now+=61000
    const old=await begin().expect(200)
    now+=61000
    const fresh=await begin().expect(200)
    await verify(old).expect(400)
    const login=(await verify(fresh).expect(200)).body
    assert.equal(login.status,'authenticated')
    assert.equal(login.registration_ticket,undefined)
    const profile=await app.get('/api/v1/users/me').set('Authorization','Bearer '+login.access_token).expect(200)
    assert.equal(profile.body.user_pid,userId)
    now+=61000
    const expiredCode=await begin().expect(200)
    now+=301000
    await verify(expiredCode).expect(400)
    const locked=await begin().expect(200)
    for(let n=0;n<5;n++)await verify(locked,'999999').expect(400)
    await verify(locked).expect(400)
  } finally {
    await pool.end();
  }
});
