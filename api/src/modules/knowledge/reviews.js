const {z,role,parse,transaction,audit,missing}=require('../../utils/operations')

// One educational response per published version. Never fetch conversation text.
const eligible = `FROM v_kb_public k JOIN messages m ON m.content_id=k.content_id
 WHERE m.sender_role='AI' AND NOT m.distress_flag`

module.exports=function reviews(router,pool,staff,clinical){
 const reviewer=role(clinical)
 router.get('/staff/reviews',staff,reviewer,async(req,res)=>{
  const items=await transaction(pool,async db=>{
   const {rows}=await db.query(`WITH usage_stats AS (
     SELECT k.content_id,count(*)::int AS uses,count(m.user_feedback)::int AS rating_count,
       round(avg(m.user_feedback),1) AS rating_mean ${eligible} GROUP BY k.content_id
    )
    SELECT s.*,k.title,k.topic,k.content_version,k.content_text,k.source_reference,
      k.is_fictional,r.decision,r.reviewed_at
    FROM usage_stats s JOIN v_kb_public k USING(content_id)
    LEFT JOIN clinical_reviews r ON r.content_id=s.content_id AND r.staff_id=$1
    ORDER BY r.reviewed_at NULLS FIRST,s.uses DESC,k.content_id`,[req.staff.sub])
   await audit(db,req.staff.sub,'clinical_reviews','queue','Read','Analysis')
   return rows
  })
  res.json({items})
 })
 router.post('/staff/reviews/:id/evaluate',staff,reviewer,async(req,res)=>{
  const {decision}=parse(z.strictObject({decision:z.enum(['Suitable','Revise'])}),req.body)
  const saved=await transaction(pool,async db=>{
   const result=await db.query(`INSERT INTO clinical_reviews(content_id,staff_id,decision)
     SELECT DISTINCT k.content_id,$2,$3 ${eligible} AND k.content_id=$1
     ON CONFLICT(content_id,staff_id) DO UPDATE SET decision=excluded.decision,reviewed_at=now()
     RETURNING content_id,decision,reviewed_at`,[req.params.id,req.staff.sub,decision])
   if(!result.rowCount)throw missing()
   await audit(db,req.staff.sub,'clinical_reviews',req.params.id,'Edit','Analysis')
   return result.rows[0]
  })
  res.json(saved)
 })
}
