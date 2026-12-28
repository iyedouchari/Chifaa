// Only supervisor-supplied phrases and resources should be deployed.
const {z}=require('zod')
const rules=z.array(z.strictObject({
 phrase:z.string().trim().min(3).max(150),
 trigger_type:z.string().trim().min(1).max(30),
 severity:z.enum(['Critical','High','Medium','Low'])
})).max(500)
const severity=['Critical','High','Medium','Low']
function normalize(s){
 return s.normalize('NFD').replace(/\p{M}/gu,'').toLowerCase().replace(/[^\p{L}\p{N}]+/gu,' ').trim()
}
function matchFaq(rows, words){
 const candidates=[]
 for(const row of rows){
  if(row.kind==='fallback')continue
  const exact=normalize(row.question)===words
  const phrases=[row.question,...row.aliases].map(normalize)
  const score=Math.max(0,...phrases.filter(p=>p&&(' '+words+' ').includes(' '+p+' ')).map(p=>p.length))
  if(score)candidates.push({row,exact,score})
 }
 const priority=({row,exact})=>row.demo_severity==='Critical'?5:row.demo_severity?4:row.kind==='support'?3:exact?2:row.kind==='social'?0:1
 return candidates.sort((a,b)=>priority(b)-priority(a)||b.score-a.score||a.row.id-b.row.id)[0]
}
function policy(config){
 const entries=rules.parse(JSON.parse(config.distressRules||'[]'))
 if(config.nodeEnv==='development')entries.push({phrase:'TEST_DETRESSE',severity:'High',trigger_type:'Test fictif'})
 if(entries.some(e=>!normalize(e.phrase)))throw Error('Invalid distress rule')
 const ordered=entries.sort((a,b)=>severity.indexOf(a.severity)-severity.indexOf(b.severity))
 const help=config.supportText?.trim()||'Vous pouvez consulter l’annuaire ou parler à une personne de confiance.'
 return async(db,message)=>{
  const words=normalize(message)
  const alert=ordered.find(e=>normalize(e.phrase)&&(' '+words+' ').includes(' '+normalize(e.phrase)+' '))
  if(alert)return {alert,reply:help+' CHIFAA ne garantit pas d’intervention immédiate.'}
  const {rows}=await db.query('SELECT id,question,answer,aliases,kind,demo_severity FROM chat_faq')
  const match=matchFaq(rows,words)
  const faq=match?.row
  if(faq?.kind==='support' && config.nodeEnv==='development'){
   const signal=config.nodeEnv==='development'&&faq.demo_severity
     ?{severity:faq.demo_severity,trigger_type:'Détresse simulée'}:undefined
   return {alert:signal,reply:[faq.answer,config.supportText?.trim(),'CHIFAA ne garantit pas d’intervention immédiate.'].filter(Boolean).join(' ')}
  }
  if(match?.exact && faq.kind==='social')return {reply:faq.answer}
  if(/\b(diagnos\w*|posolog\w*|dose\w*|dosage\w*|prescri\w*|ordonnance|medicament\w*|mg|combien de comprimes|quel traitement|ai je un cancer|est ce un cancer)\b/.test(words))
    return {reply:'CHIFAA ne peut pas établir de diagnostic ni indiquer une dose ou un traitement. Adressez-vous à votre équipe soignante.'}

  const skip=new Set('pour avec dans quelle quels quelles comment pourrais puis savoir faire veux besoin suis vous cette merci bonjour trouver donne avez plus'.split(' '))
  const terms=[...new Set(words.split(' ').filter(w=>w.length>=4&&!skip.has(w)))].slice(0,15)
  if(terms.length){
   const {rows:[article]}=await db.query(`SELECT a.*,count(*) score FROM v_kb_public a
     CROSS JOIN unnest($1::text[]) AS t(term)
     WHERE strpos(translate(lower(a.title||' '||a.topic||' '||a.content_text),
       'àâäçéèêëîïôöùûü','aaaceeeeiioouuu'),t.term)>0
     GROUP BY a.content_id,a.title,a.topic,a.content_text,a.language,a.source_type,a.source_reference,
       a.evidence_level,a.review_date,a.content_version,a.is_fictional,a.expiry_date
     ORDER BY score DESC,a.review_date DESC,a.content_id LIMIT 1`,[terms])
   if(article){
    const label=article.is_fictional?'Support pédagogique · sans validation médicale'+String.fromCharCode(10):''
    return {article,reply:label+article.title+'\n'+article.content_text+'\nSource · '+article.source_reference}
   }
  }
  return {reply:(faq?.kind==='social' && faq.answer)||rows.find(r=>r.kind==='fallback').answer}
 }
}
module.exports={policy,matchFaq,normalize}