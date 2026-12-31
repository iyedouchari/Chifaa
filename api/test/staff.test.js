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

test('Admin manages staff with restricted SQL grants and immediate session invalidation',
  {skip:!process.env.CHIFAA_ROLLBACK},async()=>{
  const {db,pool}=await require('./rollback').isolated({appRole:false});
  try{
    const api=request(createApp({pool,config:{jwtSecret:crypto.randomBytes(32)}}));
    const password=crypto.randomBytes(18).toString('hex');
    const reset=crypto.randomBytes(18).toString('hex');
    const login=(login,pass=password)=>api.post('/api/v1/staff/login').send({login,password:pass});
    await db.query("INSERT INTO staff(staff_id,login,role,password_hash,mfa_enabled) VALUES('owner','owner','Admin',$1,false)",[await argon.hash(password)]);
    await db.query('SET LOCAL ROLE chifaa_app');
    const token=(await login('owner').expect(200)).body.access_token;
    const base='/api/v1/staff/accounts';
    const auth=(req,key=token)=>req.set('Authorization','Bearer '+key);
    const change=(id,body,key)=>auth(api.put(base+'/'+id),key).send(body);
    const create=body=>auth(api.post(base)).send(body);
    const list=()=>auth(api.get('/api/v1/staff/sections/admin'));
    const input={login:'agent',password,role:'Content team'};
    await api.post(base).send(input).expect(401);
    await create({...input,role:'Unknown'}).expect(400);
    await create({...input,password:'short'}).expect(400);
    const row=(await create(input).expect(201)).body;
    const id=row.staff_id;
    assert.equal(row.active,true);
    assert.ok(!('password_hash' in row));
    await create(input).expect(409);
    const other=(await login('agent').expect(200)).body.access_token;
    await auth(api.post(base),other).send(input).expect(403);
    await change(id,{role:'Admin'},other).expect(403);
    await change('owner',{active:false}).expect(409);
    await change('owner',{role:'Clinical reviewer'}).expect(409);
    await change(id,{login:'owner'}).expect(409);
    await change(id,{login:'editor',role:'Clinical reviewer'}).expect(200);
    await auth(api.get('/api/v1/staff/sections/content'),other).expect(401);
    const clinical=()=>api.get('/api/v1/staff/sections/clinical');
    const session=(await login('editor').expect(200)).body.access_token;
    await auth(clinical(),session).expect(200);
    await change(id,{active:false}).expect(200);
    await login('editor').expect(401);
    await auth(clinical(),session).expect(401);
    const items=(await list().expect(200)).body.accounts;
    assert.equal(items.filter(x=>x.active).length,1);
    assert.equal(items.filter(x=>!x.active).length,1);
    assert.ok(items.every(x=>!('password_hash' in x)));
    await change(id,{active:true}).expect(200);
    await auth(clinical(),session).expect(401);
    const before=(await login('editor').expect(200)).body.access_token;
    await change(id,{password:reset}).expect(200);
    await auth(clinical(),before).expect(401);
    await login('editor').expect(401);
    await login('editor',reset).expect(200);
    const {rows:[stored]}=await db.query('SELECT password_hash FROM staff WHERE staff_id=$1',[id]);
    assert.ok(stored.password_hash.startsWith('$argon2id$'));
    assert.ok(await argon.verify(stored.password_hash,reset));
    await auth(api.delete(base+'/'+id)).expect(404);
    await auth(api.post('/api/v1/staff/logout')).expect(204);
    await list().expect(401);
  }finally{await pool.end()}
});
