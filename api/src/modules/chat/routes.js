const {z,parse,text,empty,patient,transaction}=require('../../utils/operations')
const {history,send,rate}=require('./repository')
const {policy}=require('./policy')
module.exports=(router,pool,auth,config)=>{
 const respond=policy(config)
 const run=change=>async(req,res)=>{
  const result=await transaction(pool,async db=>{
   await patient(db,req.userId,true)
   if(req.params.id)parse(z.uuid(),req.params.id)
   const created=change?await change(db,req):null
   const items=await history(db,req.userId)
   return created?.session_id?{items,session_id:created.session_id}:{items}
  })
  res.status(req.method==='POST'?201:200).json(result)
 }
 router.get('/chat',auth,run())
 router.post('/chat',auth,run(async(db,req)=>{
  parse(empty,req.body)
  const {rows}=await db.query("INSERT INTO chat_sessions(user_pid,channel) VALUES($1,'App') RETURNING session_id",[req.userId])
  return rows[0]
 }))
 router.post('/chat/:id/messages',auth,run((db,req)=>{
  const body=parse(z.strictObject({message_text:text(2000)}),req.body)
  return send(db,req.userId,req.params.id,body.message_text,respond)
 }))
 router.put('/chat/:id/rating',auth,run((db,req)=>{
  const body=parse(z.strictObject({message_id:z.uuid(),user_feedback:z.int().min(1).max(5)}),req.body)
  return rate(db,req.userId,req.params.id,body)
 }))
}