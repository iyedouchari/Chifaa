const {randomUUID}=require('node:crypto');
const argon=require('argon2');
const jwt=require('jsonwebtoken');
const {ApiError}=require('../../utils/errors');
const roles={'Admin':'admin','Data steward':'data','Clinical reviewer':'clinical','Safety reviewer':'safety','Content team':'content'};
const denied=()=>new ApiError(401,'STAFF_AUTH_REQUIRED','Invalid staff credentials or session');
module.exports=function(app,router,pool,config){
  const sessions=new Map();
  const options={issuer:'chifaa-api',audience:'chifaa-staff'};
  router.post('/staff/login',async(req,res)=>{
    const {login,password}=req.body||{};
    if(typeof login!=='string'||typeof password!=='string'||!password||password.length>256) throw denied();
    const {rows:[user]}=await pool.query('SELECT * FROM staff WHERE login=$1 AND active',[login]);
    if(!user||user.mfa_enabled||!roles[user.role]||!await argon.verify(user.password_hash,password)) throw denied();
    const id=randomUUID();
    for(const [key,expiry] of sessions) if(expiry<=Date.now()) sessions.delete(key);
    const access_token=jwt.sign({role:user.role},config.jwtSecret,{...options,subject:user.staff_id,
      algorithm:'HS256',jwtid:id,expiresIn:'15m'});
    sessions.set(id,Date.now()+900000);
    res.json({access_token,section:roles[user.role]});
  });
  async function staff(req,res,next){
    let claims;
    try{
      claims=jwt.verify(/^Bearer (\S+)$/.exec(req.get('authorization'))[1],config.jwtSecret,{...options,algorithms:['HS256']});
    }catch{throw denied();}
    if(!sessions.has(claims.jti)) throw denied();
    const account=await pool.query('SELECT 1 FROM staff WHERE staff_id=$1 AND role=$2 AND active AND NOT mfa_enabled',[claims.sub,claims.role]);
    if(!account.rowCount) throw denied();
    req.staff=claims;
    next();
  }
  router.post('/staff/logout',staff,(req,res)=>{sessions.delete(req.staff.jti);res.sendStatus(204);});
  router.get('/staff/sections/:section',staff,async(req,res)=>{
    if(roles[req.staff.role]!==req.params.section) throw new ApiError(403,'FORBIDDEN','Role required');
    const info={section:req.params.section,role:req.staff.role,staff_id:req.staff.sub};
    if(req.staff.role==='Admin'){
      const {rows}=await pool.query('SELECT login,role,active FROM staff ORDER BY role,login');
      info.accounts=rows;
    }
    res.json(info);
  });
  return staff;
};
