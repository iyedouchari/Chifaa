const {z,text,role,parse,transaction,audit,missing,conflict,blocked}=require('../../utils/operations')
const status=z.enum(['Open','In progress','Resolved','Closed'])
const severity=z.enum(['Critical','High','Medium','Low'])
const update=z.strictObject({
 reviewer_id:text(10),event_status:status,
 action_taken:z.enum(['Resource shared','Human contacted','Referral','None needed']).optional(),
 referral_outcome:z.enum(['Contacted','Attended','Declined','Unknown','N/A']).optional()
})
const columns=`event_id,severity,trigger_type,event_status,flagged_at,reviewer_id,action_taken,
 resolved_at,referral_outcome,EXTRACT(EPOCH FROM resolved_at-flagged_at)::int AS resolution_seconds`
module.exports=(router,pool,staff)=>{
 const safety=role('Safety reviewer')
 router.get('/staff/safety/reviewers',staff,safety,async(req,res)=>{
  const {rows}=await pool.query("SELECT staff_id FROM staff WHERE active AND role='Safety reviewer' ORDER BY staff_id")
  res.json({items:rows})
 })
 router.get(['/staff/safety','/staff/safety/:id'],staff,safety,async(req,res)=>{
  const f=parse(z.strictObject({severity:severity.optional(),event_status:status.optional()}),req.query)
  const id=parse(z.uuid().optional(),req.params.id)
  const items=await transaction(pool,async db=>{
   const {rows}=await db.query(`SELECT ${columns} FROM safety_events
    WHERE ($1::text IS NULL OR severity=$1) AND ($2::text IS NULL OR event_status=$2)
    AND ($3::uuid IS NULL OR event_id=$3)
    ORDER BY CASE severity WHEN 'Critical' THEN 1 WHEN 'High' THEN 2 WHEN 'Medium' THEN 3 ELSE 4 END,flagged_at`,
    [f.severity,f.event_status,id])
   if(id&&!rows.length)throw missing()
   await audit(db,req.staff.sub,'safety_events',id||'queue','Read','Safety follow-up')
   return rows
  })
  res.json(id?items[0]:{items})
 })
 router.post('/staff/safety/:id/update',staff,safety,async(req,res)=>{
  const id=parse(z.uuid(),req.params.id),b=parse(update,req.body)
  const result=await transaction(pool,async db=>{
   const {rows:[event]}=await db.query('SELECT * FROM safety_events WHERE event_id=$1 FOR UPDATE',[id])
   if(!event)throw missing()
   if(event.reviewer_id&&event.reviewer_id!==req.staff.sub)throw blocked()
   const next={'Open':['Open','In progress'],'In progress':['In progress','Resolved'],'Resolved':['Resolved','Closed'],'Closed':[]}
   if(!next[event.event_status].includes(b.event_status))throw conflict()
   const assignee=await db.query("SELECT 1 FROM staff WHERE staff_id=$1 AND active AND role='Safety reviewer'",[b.reviewer_id])
   if(!assignee.rowCount)throw conflict()
   const done=['Resolved','Closed'].includes(b.event_status)
   if(done&&!b.action_taken&&!event.action_taken)throw conflict()
   const {rows:[saved]}=await db.query(`UPDATE safety_events SET reviewer_id=$2,event_status=$3,
     action_taken=$4,referral_outcome=$5,resolved_at=CASE WHEN $6 THEN coalesce(resolved_at,now()) END
     WHERE event_id=$1 RETURNING ${columns}`,[id,b.reviewer_id,b.event_status,b.action_taken||event.action_taken,b.referral_outcome||event.referral_outcome,done])
   await audit(db,req.staff.sub,'safety_events',id,'Edit','Safety follow-up')
   return saved
  })
  res.json(result)
 })
}
