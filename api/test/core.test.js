'use strict';
const { test } = require('node:test');
const assert = require('node:assert/strict');
const crypto = require('node:crypto');
const { normalizePhone, hashPhone, encryptIdentity, decryptIdentity } = require('../src/utils/identity');
const { OtpStore } = require('../src/modules/auth/otp');
const { simulateSms } = require('../src/modules/auth/demo-sms');

test('SMS de développement limité à CHIFAA_API_35, code à usage unique',async()=>{
  const calls=[];
  async function run(...args){
    calls.push(args);
    if(args[0]==='devices')return 'phone\tdevice\nemulator-5554\tdevice\nemulator-5556\tdevice\n';
    if(args[1]==='emulator-5554')return 'Pixel_6\r\nOK\r\n';
    return args[3]==='getprop'?'CHIFAA\r\n':'OK\r\n';
  }
  let delivery;
  const store=new OtpStore({key:crypto.randomBytes(32),codeFactory:()=> '012345',
    deliver:(_,code)=>{delivery=simulateSms(code,run)}});
  const id=store.request('00000001');
  assert.equal(await delivery,true);
  assert.equal(calls.length,4);
  assert.deepEqual(calls[3].slice(0,6),['-s','emulator-5556','emu','sms','send','5556']);
  const code=calls[3][6].match(/\d{6}/)[0];
  assert.equal(store.verify(id,code),'00000001');
  assert.throws(()=>store.verify(id,code));
  assert.equal(await simulateSms('123456',async()=> 'phone\tdevice\n'),false);
});
const { validateRegistration, authService } = require('../src/modules/auth/service');
const { validateProfile } = require('../src/modules/users/profile');
const { loadConfig } = require('../src/config');
const key = crypto.randomBytes(32);
const PROFILE = { age_band: '18–29', governorate: 'TN-11', preferred_language: 'French' };
const REG = { age_confirmed_18plus: true, registration_ticket: 'ticket', consent_version: 'v0.2', consents: { service: true, health: false, survey: false }, profile: PROFILE };

test('normalize phone and validate closed profile values', () => {
  assert.equal(normalizePhone('00000000'), '+21600000000'); // fictional number only
  assert.throws(() => normalizePhone('not a phone'));
  assert.deepEqual(validateProfile(PROFILE), PROFILE);
  assert.throws(() => validateProfile({ ...PROFILE, governorate: 'TN-00' }));
});
test('identity encryption round trips, randomized ciphertext, keyed deterministic lookup', () => {
  const phone = '+21600000000';
  const a = encryptIdentity(phone, key), b = encryptIdentity(phone, key);
  assert.notDeepEqual(a, b);
  assert.equal(decryptIdentity(a, key), phone);
  const altered = Buffer.from(a); altered[altered.length-1] ^= 1;
  assert.throws(() => decryptIdentity(altered, key));
  assert.equal(hashPhone(phone, key), hashPhone(phone, key));
  assert.notEqual(hashPhone(phone, key), hashPhone(phone, crypto.randomBytes(32)));
});
test('registration rejects minor, missing service consent, stale version and incomplete choices', () => {
  assert.deepEqual(validateRegistration(REG), PROFILE);
  assert.throws(() => validateRegistration({ ...REG, age_confirmed_18plus: false }));
  assert.throws(() => validateRegistration({ ...REG, consents: { ...REG.consents, service: false } }));
  assert.throws(() => validateRegistration({ ...REG, consent_version: 'v0.0' }));
  assert.throws(() => validateRegistration({ ...REG, consents: { service: true } }));
});
test('OTP expiry, cooldown, single use and attempts', () => {
  let now = 0, delivered;
  const store = new OtpStore({ key, now: () => now, codeFactory: () => '123456', deliver: (id, code) => { delivered = code; } });
  const phone = '+21600000000';
  let id = store.request(phone);
  assert.equal(delivered, '123456');
  assert.throws(() => store.request(phone), e => e.status === 429);
  for (let i = 0; i < 5; i++) assert.throws(() => store.verify(id, '000000'));
  assert.throws(() => store.verify(id, delivered));
  now += 61_000;
  id = store.request(phone);
  assert.equal(store.verify(id, delivered), phone);
  assert.throws(() => store.verify(id, delivered));
  now += 61_000;
  id = store.request(phone);
  now += 301_000;
  assert.throws(() => store.verify(id, delivered));
});
test('registration ticket cannot be used simultaneously or after success', () => {
  const store = new OtpStore({ key, deliver() {} });
  const ticket = store.issueTicket('+21600000000');
  const claim = store.claimTicket(ticket);
  assert.throws(() => store.claimTicket(ticket));
  claim.finish(false);
  const retry = store.claimTicket(ticket);
  retry.finish(true);
  assert.throws(() => store.claimTicket(ticket));
});
test('registration coordinates pseudonymous profile, protected identity and granted consent transaction', async () => {
  const queries = [], phone = '+21600000000', userId = crypto.randomUUID();
  const client = { async query(sql, args) { queries.push([sql, args]); return { rows: sql.startsWith('INSERT INTO users') ? [{user_pid:userId, ...PROFILE}] : [] }; }, release() {} };
  let committed = false;
  const svc = authService({ pool: { connect: async () => client }, config: { encryptionKey:key, phoneHashKey:key },
    otp: { claimTicket: () => ({ phone, finish: success => { committed = success; } }) },
    issueAccessToken: id => 'token-' + id });
  const result = await svc.register(REG);
  assert.equal(result.user.user_pid,userId);
  assert.ok(committed);
  assert.equal(queries[0][0],'BEGIN');
  assert.equal(queries.at(-1)[0],'COMMIT');
  const identity = queries.find(([s]) => s.startsWith('INSERT INTO identities'));
  assert.equal(decryptIdentity(identity[1][1],key),phone);
  assert.equal(identity[1][2],hashPhone(phone,key));
  const grants = queries.filter(([s]) => s.startsWith('INSERT INTO consents'));
  assert.equal(grants.length,3);
  assert.equal(grants.filter(([sql])=>sql.includes("'Declined'")).length,2);
  assert.equal(grants[0][1][1],'Service use');
});
test('configuration rejects reused keys and production demo OTP', () => {
  const env={DATABASE_URL:'postgres://local/test',JWT_SECRET:crypto.randomBytes(32).toString('hex'),ENCRYPTION_KEY:crypto.randomBytes(32).toString('hex'),PHONE_HASH_KEY:crypto.randomBytes(32).toString('hex'),NODE_ENV:'development',DEMO_OTP:'true'};
  assert.ok(loadConfig(env).demoOtp);
  assert.throws(() => loadConfig({...env,PHONE_HASH_KEY:env.JWT_SECRET}));
  assert.throws(() => loadConfig({...env,NODE_ENV:'production'}));
});
