const {z,text,empty,today,role,parse,transaction,audit,missing,conflict}=require('../../utils/operations')
const languages=z.enum(['Darija','French','MSA'])
const fields={
 title:text(200),topic:text(50),content_text:text(18000),language:languages,
 source_type:text(25),source_reference:text(1000),
 evidence_level:z.enum(['High','Moderate','Low','Expert opinion']),
 local_applicability:z.enum(['Applies','Needs adaptation','Not applicable']),
 content_version:text(10).regex(/^v\d+\.\d+$/),expiry_date:z.iso.date().refine(d=>d>today())
}
const article=z.strictObject(fields)
const review=z.strictObject({review_date:z.iso.date().refine(d=>d<=today()),expiry_date:fields.expiry_date})
const filter=z.strictObject({q:text(150).optional(),topic:fields.topic.optional(),language:languages.optional()})
const columns=Object.keys(fields)
const args=columns.map((_,i)=>'$'+(i+1))
const editorial='Content team',clinical='Clinical reviewer'
async function list(req,res,pool){
 const {q,topic,language}=parse(filter,req.query)
 const {rows}=await pool.query(`SELECT v_kb_public.*, 'Clinically approved'::text AS approval_status FROM v_kb_public
  WHERE ($1::text IS NULL OR strpos(lower(title||' '||topic||' '||content_text),lower($1))>0)
  AND ($2::text IS NULL OR topic=$2) AND ($3::text IS NULL OR language=$3)
  AND ($4::text IS NULL OR content_id=$4) ORDER BY title,content_id`,[q,topic,language,req.params.id])
 if(req.params.id&&!rows.length)throw missing()
 res.json(req.params.id?rows[0]:{items:rows})
}
async function change(db,req,action){
 let id=req.params.id
 const actor=req.staff.sub
 let current
 if(action!=='create'){
  current=(await db.query('SELECT * FROM kb_items WHERE content_id=$1 FOR UPDATE',[id])).rows[0]
  if(!current)throw missing()
 }
 if(['create','version','edit'].includes(action)){
  const data=parse(article,req.body)
  const values=columns.map(k=>data[k])
  if(action==='edit'){
   if(current.approval_status!=='Draft'||current.submitted_at)throw conflict()
   await db.query('UPDATE kb_items SET '+columns.map((k,i)=>k+'='+args[i]).join(',')+' WHERE content_id=$'+(values.length+1),[...values,id])
  }else{
   if(current&&(current.approval_status!=='Clinically approved'||current.superseded_by||data.content_version===current.content_version))throw conflict()
   const created=await db.query(`INSERT INTO kb_items(${columns.join(',')},previous_id)
    VALUES(${args.join(',')},$${values.length+1}) RETURNING content_id`,[...values,id])
   id=created.rows[0].content_id
  }
 }else if(action==='submit'){
  parse(empty,req.body)
  if(current.approval_status!=='Draft'||current.submitted_at)throw conflict()
  await db.query('UPDATE kb_items SET submitted_at=now() WHERE content_id=$1',[id])
 }else if(action==='approve'){
  const {review_date,expiry_date}=parse(review,req.body)
  if(current.approval_status!=='Draft'||!current.submitted_at)throw conflict()
  if(current.previous_id){
   const parent=await db.query(`UPDATE kb_items SET superseded_by=$1 WHERE content_id=$2
     AND superseded_by IS NULL AND content_version<>$3`,[id,current.previous_id,current.content_version])
   if(!parent.rowCount)throw conflict()
  }
  await db.query(`UPDATE kb_items SET approval_status='Clinically approved',clinical_reviewer=$2,
   review_date=$3,expiry_date=$4,submitted_at=NULL WHERE content_id=$1`,[id,actor,review_date,expiry_date])
 }else{
  parse(empty,req.body)
  if(current.approval_status!=='Clinically approved')throw conflict()
  await db.query("UPDATE kb_items SET approval_status='Retired' WHERE content_id=$1",[id])
 }
 await audit(db,actor,'kb_items',id)
 return {content_id:id}
}
module.exports=(router,pool,auth,service,staff)=>{
 require('./reviews')(router,pool,staff,clinical)
 router.get(['/knowledge','/library','/knowledge/:id','/library/:id'],auth,service,(req,res)=>list(req,res,pool))
 router.get('/staff/knowledge',staff,role(editorial,clinical),async(req,res)=>{
  const {rows}=await pool.query(`SELECT k.*,CASE WHEN submitted_at IS NOT NULL THEN 'review' ELSE '' END queue,
   EXISTS(SELECT 1 FROM kb_items x WHERE x.previous_id=k.content_id) AS has_revision
   FROM kb_items k ORDER BY submitted_at NULLS LAST,content_id DESC`)
  if(req.staff.role===clinical){
   const scores=await pool.query(`SELECT content_id,count(*)::int AS votes,round(avg(user_feedback),1) AS average
     FROM messages WHERE content_id IS NOT NULL AND user_feedback IS NOT NULL GROUP BY content_id`)
   const byId=new Map(scores.rows.map(r=>[r.content_id,r]))
   for(const row of rows){
    const score=byId.get(row.content_id)
    row.rating_count=score?.votes||0
    row.rating_mean=score?.average??null
   }
  }
  res.json({items:rows})
 })
 for(const action of ['create','version','edit','submit','approve','retire']){
  const path=action==='create'?'/create':'/:id/'+action
  router.post('/staff/knowledge'+path,staff,role(['approve','retire'].includes(action)?clinical:editorial),async(req,res)=>{
   const result=await transaction(pool,db=>change(db,req,action))
   res.status(['create','version'].includes(action)?201:200).json(result)
  })
 }
}
