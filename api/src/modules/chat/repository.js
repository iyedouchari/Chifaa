const {missing}=require('../../utils/operations')
async function history(db,id){
 const {rows}=await db.query(`SELECT s.session_id,s.channel,s.started_at,s.ended_at,
   COALESCE((SELECT json_agg(json_build_object(
     'message_id',m.message_id,'sender_role',m.sender_role,'message_timestamp',m.message_timestamp,
     'message_text',CASE WHEN m.content_id IS NOT NULL AND a.content_id IS NULL
         THEN 'Cette fiche n’est plus disponible.' ELSE m.message_text END,
     'content_id',a.content_id,'user_feedback',m.user_feedback,'distress_flag',m.distress_flag,
     'topic_tag',m.topic_tag,'detected_language',m.detected_language)
     ORDER BY m.message_timestamp,m.message_id)
     FROM messages m LEFT JOIN v_kb_public a ON a.content_id=m.content_id
     WHERE m.session_id=s.session_id),'[]'::json) messages
   FROM chat_sessions s WHERE s.user_pid=$1 ORDER BY s.started_at DESC,s.session_id`,[id])
 return rows
}
async function owned(db,id,session){
 const result=await db.query('SELECT 1 FROM chat_sessions WHERE session_id=$1 AND user_pid=$2 AND ended_at IS NULL FOR UPDATE',[session,id])
 if(!result.rowCount)throw missing()
}
async function send(db,id,session,message,respond){
 await owned(db,id,session)
 const start=Date.now()
 const {alert,reply,article,topic}=await respond(db,message)
 const language=/\p{Script=Arabic}/u.test(message)?(/[A-Za-z]/.test(message)?'Mixed':'MSA'):'French'
 await db.query(`INSERT INTO messages(session_id,sender_role,message_text,detected_language,topic_tag,distress_flag,message_timestamp)
  VALUES($1,'User',$2,$3,$4,$5,clock_timestamp())`,[session,message,language,article?.topic,!!alert])
 await db.query(`INSERT INTO messages(session_id,sender_role,message_text,detected_language,topic_tag,distress_flag,
    content_id,response_latency_ms,message_timestamp,kb_version)
    VALUES($1,'AI',$2,'French',$3,$4,$5,$6,clock_timestamp(),CASE WHEN $5::varchar IS NOT NULL
    THEN 'KB-'||to_char($7::date,'YYYYMMDD') END)`,[session,reply,article?.topic??topic,!!alert,article?.content_id,Math.max(0,Date.now()-start),article?.review_date])
 if(alert)await db.query('INSERT INTO safety_events(user_pid,session_id,trigger_type,severity) VALUES($1,$2,$3,$4)',[id,session,alert.trigger_type,alert.severity])
}
async function rate(db,id,session,body){
 await owned(db,id,session)
 const result=await db.query(`UPDATE messages SET user_feedback=$1 WHERE message_id=$2 AND session_id=$3 AND sender_role='AI'`,
   [body.user_feedback,body.message_id,session])
 if(!result.rowCount)throw missing()
}
module.exports={history,send,rate}