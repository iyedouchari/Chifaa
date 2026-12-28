const test=require('node:test');
const assert=require('node:assert/strict');
const request=require('supertest');
const argon=require('argon2');
const {Pool}=require('pg');
const {createApp}=require('../src/app');
const crypto=require('node:crypto');
const connectionString=process.env.CHIFAA_TEST_DATABASE_URL;
test('B1 role isolation, session revocation and disabled staff',{skip:!connectionString&&!process.env.CHIFAA_ROLLBACK},async()=>{
  const pool=process.env.CHIFAA_ROLLBACK?(await require('./rollback').isolated({appRole:false})).pool:new Pool({connectionString});
  const app=request(createApp({pool,config:{jwtSecret:crypto.randomBytes(32)}}));
  const password='fictional',hash=await argon.hash(password);
  const ids=[];
  try{
    await app.get('/staff/').expect(404);
    await app.get('/staff/react.js').expect(404);
    for(const [section,role] of Object.entries({data:'Data steward',clinical:'Clinical reviewer',safety:'Safety reviewer',content:'Content team'})){
      const login=crypto.randomBytes(5).toString('hex');
      await pool.query('INSERT INTO staff(staff_id,login,password_hash,role,mfa_enabled) VALUES($1,$1,$2,$3,false)',[login,hash,role]);
      ids.push(login);
      const sign=p=>app.post('/api/v1/staff/login').send({login,password:p});
      await sign('incorrect').expect(401);
      const session=(await sign(password).expect(200)).body;
      assert.equal(session.section,section);
      const auth=r=>r.set('Authorization','Bearer '+session.access_token);
      const get=s=>auth(app.get('/api/v1/staff/sections/'+s));
      await get(section).expect(200);
      await get(section==='data'?'clinical':'data').expect(403);
      await auth(app.get('/api/v1/users/me')).expect(401);
      await auth(app.post('/api/v1/staff/logout')).expect(204);
      await get(section).expect(401);
      Object.assign(session,(await sign(password)).body);
      await pool.query('UPDATE staff SET mfa_enabled=true WHERE login=$1',[login])
      await get(section).expect(401)
      await sign(password).expect(401)
      await pool.query('UPDATE staff SET mfa_enabled=false WHERE login=$1',[login])
      Object.assign(session,(await sign(password)).body)
      await pool.query('UPDATE staff SET active=false WHERE login=$1',[login]);
      await get(section).expect(401);
      await sign(password).expect(401);
    }
  }finally{
    await pool.query('DELETE FROM staff WHERE staff_id=ANY($1)',[ids]);
    await pool.end();
  }
});
