const {randomUUID}=require('node:crypto');
const argon=require('argon2');
const jwt=require('jsonwebtoken');
const {ApiError}=require('../../utils/errors');
const roles={'Admin':'admin','Data steward':'data','Clinical reviewer':'clinical','Safety reviewer':'safety','Content team':'content'};
const denied=()=>new ApiError(401,'STAFF_AUTH_REQUIRED','Invalid staff credentials or session');
const {z,parse,transaction,blocked,missing}=require('../../utils/operations');
const fields={
  login:z.string().trim().min(1).max(100).regex(/^[\p{L}\p{N}._@+-]+$/u),
  role:z.enum(Object.keys(roles)),
  password:z.string().min(12).max(256).refine(s=>s.trim().length>=12),
  active:z.boolean()
};
const create=z.strictObject({...fields,active:fields.active.default(true)});
const update=z.strictObject(fields).partial().refine(body=>Object.keys(body).length>0);
const columns='staff_id,login,role,active';
module.exports=function(app,router,pool,config){
  const sessions=new Map();
  const options={issuer:'chifaa-api',audience:'chifaa-staff'};
  router.post('/staff/login',async(req,res)=>{
    const {login,password}=req.body||{};
    if(typeof login!=='string'||typeof password!=='string'||!password||password.length>256) throw denied();
    const {rows:[user]}=await pool.query('SELECT * FROM staff WHERE login=$1 AND active',[login]);
    if(!user||user.mfa_enabled||!roles[user.role]||!await argon.verify(user.password_hash,password)) throw denied();
    const id=randomUUID();
    for(const [key,session] of sessions) if(session.expiry<=Date.now()) sessions.delete(key);
    const access_token=jwt.sign({role:user.role},config.jwtSecret,{...options,subject:user.staff_id,
      algorithm:'HS256',jwtid:id,expiresIn:'15m'});
    sessions.set(id,{expiry:Date.now()+900000,user:user.staff_id});
    res.json({access_token,section:roles[user.role]});
  });
  async function staff(req,res,next){
    let claims;
    try{
      claims=jwt.verify(/^Bearer (\S+)$/.exec(req.get('authorization'))[1],config.jwtSecret,{...options,algorithms:['HS256']});
    }catch{throw denied();}
    if(!sessions.has(claims.jti)) throw denied();
    const account=await pool.query('SELECT 1 FROM staff WHERE staff_id=$1 AND role=$2 AND active AND NOT mfa_enabled',[claims.sub,claims.role]);
    if(!account.rowCount || !sessions.has(claims.jti)) throw denied();
    req.staff=claims;
    next();
  }
  router.post('/staff/logout',staff,(req,res)=>{sessions.delete(req.staff.jti);res.sendStatus(204);});
  router.get('/staff/sections/:section',staff,async(req,res)=>{
    if(roles[req.staff.role]!==req.params.section) throw new ApiError(403,'FORBIDDEN','Role required');
    const info={section:req.params.section,role:req.staff.role,staff_id:req.staff.sub};
    if(req.staff.role==='Admin'){
      const {rows}=await pool.query(`SELECT ${columns} FROM staff ORDER BY role,login`);
      info.accounts=rows;
    }
    res.json(info);
  });
  function admin(req,res,next){
    if(req.staff.role!=='Admin') throw blocked();
    next();
  }

  async function save(req,res){
    const creating=req.method==='POST';
    const body=parse(creating?create:update,req.body);
    const id=creating?randomUUID().replaceAll('-','').slice(0,10):req.params.id;
    if(id===req.staff.sub && (body.active===false || (body.role && body.role!=='Admin')))
      throw new ApiError(409,'SELF_LOCKOUT','Cannot disable or demote your own account');
    const hash=body.password?await argon.hash(body.password,{type:argon.argon2id}):null;
    const result=await transaction(pool,async db=>{
      // Recheck the caller under lock after hashing and serialize concurrent role changes.
      const {rows}=await db.query(`SELECT ${columns},mfa_enabled FROM staff
        WHERE staff_id IN ($1,$2) ORDER BY staff_id FOR UPDATE`,[req.staff.sub,id]);
      const owner=rows.find(row=>row.staff_id===req.staff.sub);
      if(!sessions.has(req.staff.jti)||!owner?.active||owner.mfa_enabled||owner.role!=='Admin') throw denied();
      if(creating){
        const inserted=await db.query(`INSERT INTO staff(staff_id,login,role,password_hash,active,mfa_enabled)
          VALUES($1,$2,$3,$4,$5,false) RETURNING ${columns}`,[id,body.login,body.role,hash,body.active]);
        return {account:inserted.rows[0],revoke:false};
      }
      const old=rows.find(row=>row.staff_id===id);
      if(!old) throw missing();
      const changed=await db.query(`UPDATE staff SET login=$2,role=$3,active=$4,
          password_hash=COALESCE($5,password_hash) WHERE staff_id=$1 RETURNING ${columns}`,
          [id,body.login??old.login,body.role??old.role,body.active??old.active,hash]);
      const account=changed.rows[0];
      return {account,revoke:!!hash||old.role!==account.role||old.active!==account.active||old.login!==account.login};
    });
    if(result.revoke) for(const [key,session] of sessions) if(session.user===id) sessions.delete(key);
    res.status(creating?201:200).json(result.account);
  }
  router.post('/staff/accounts',staff,admin,save);
  router.put('/staff/accounts/:id',staff,admin,save);
  return staff;
};
