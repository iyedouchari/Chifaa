const {z,text,today,role,parse,transaction,audit,missing}=require('../../utils/operations')
const {GOVERNORATES}=require('../users/profile')
const categories=z.enum(['Oncology','Psychological','Legal','Fertility','Financial','Peers','Prosthetics and wigs','Transport','CNAM support'])
const governorate=z.enum(GOVERNORATES)
const verification_method=z.enum(['Phone call','Site visit','Partner confirmation'])
const service=z.strictObject({
 org_name:text(200),service_type:categories,governorate,address:text(500),
 contact_phone:text(20).regex(/^\+?[\d ]+$/).refine(p=>/^\+?\d{8,15}$/.test(p.replaceAll(' ',''))),
 cost:z.enum(['Free','Covered by CNAM','Paid','Unknown']),
 languages:z.array(z.enum(['Darija','French','MSA'])).min(1).max(3).refine(a=>new Set(a).size===a.length),
 verified_date:z.iso.date().refine(d=>d<=today()),verification_method
})
const filters=z.strictObject({governorate:governorate.optional(),service_type:categories.optional(),q:text(150).optional()})
async function list(pool,req,res){
 const f=parse(filters,req.query)
 const {rows}=await pool.query(`SELECT o.*,verified_date < (CURRENT_DATE-INTERVAL '12 months') AS overdue,
  ARRAY(SELECT language FROM organisation_languages l WHERE l.org_id=o.org_id ORDER BY language) languages
  FROM organisations o WHERE ($1::text IS NULL OR governorate=$1)
  AND ($2::text IS NULL OR service_type=$2) AND ($3::text IS NULL OR org_id=$3)
  AND ($4::text IS NULL OR strpos(lower(org_name||' '||coalesce(address,'')),lower($4))>0)
  ORDER BY org_name,org_id`,[f.governorate,f.service_type,req.params.id,f.q])
 if(req.params.id&&!rows.length)throw missing()
 res.json(req.params.id?rows[0]:{items:rows})
}
async function change(db,req,action){
 let id=req.params.id
 if(action==='verify'){
  const body=parse(z.strictObject({verification_method}),req.body)
  const result=await db.query('UPDATE organisations SET verified_date=CURRENT_DATE,verification_method=$2 WHERE org_id=$1',[id,body.verification_method])
  if(!result.rowCount)throw missing()
 }else{
  const b=parse(service,req.body)
  const args=[b.org_name,b.service_type,b.governorate,b.address,b.contact_phone,b.cost,b.verified_date,b.verification_method]
  if(action==='create'){
   id=(await db.query(`INSERT INTO organisations(org_name,service_type,governorate,address,contact_phone,cost,verified_date,verification_method)
    VALUES($1,$2,$3,$4,$5,$6,$7,$8) RETURNING org_id`,args)).rows[0].org_id
  }else{
   const result=await db.query(`UPDATE organisations SET org_name=$1,service_type=$2,governorate=$3,address=$4,
     phone_validated=phone_validated AND contact_phone IS NOT DISTINCT FROM $5,contact_phone=$5,cost=$6,verified_date=$7,verification_method=$8
     WHERE org_id=$9`,[...args,id])
   if(!result.rowCount)throw missing()
   await db.query('DELETE FROM organisation_languages WHERE org_id=$1',[id])
  }
  await db.query('INSERT INTO organisation_languages(org_id,language) SELECT $1::varchar,unnest($2::text[])',[id,b.languages])
 }
 await audit(db,req.staff.sub,'organisations',id)
 return {org_id:id}
}
module.exports=(router,pool,auth,serviceConsent,staff)=>{
 const content=role('Content team')
 router.get(['/directory','/directory/:id'],auth,serviceConsent,(req,res)=>list(pool,req,res))
 router.get(['/staff/directory','/staff/directory/:id'],staff,content,(req,res)=>list(pool,req,res))
 for(const action of ['create','edit','verify']){
  router.post('/staff/directory'+(action==='create'?'/create':'/:id/'+action),staff,content,async(req,res)=>{
   const result=await transaction(pool,db=>change(db,req,action))
   res.status(action==='create'?201:200).json(result)
  })
 }
}