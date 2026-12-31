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
// Phrases are search keys. Never use the sample FAQ as clinical content.
const topics=[
 ['types de cancer','types du cancer'],['stades du cancer','stade du cancer'],
 ['diagnostic','parcours diagnostique'],['cancer du sein','سرطان الثدي'],
 ['chimiotherapie','chimio','العلاج الكيميائي'],['radiotherapie','العلاج الاشعاعي'],
 ['hormonotherapie','العلاج الهرموني'],['traitements possibles','types de traitements'],
 ['fatigue','fatiguee','epuisee','epuise','fatiguees','epuisement','epuisee','التعب'],['nausee','nausees','الغثيان'],
 ['douleur','douleurs','الالم'],['cheveux','alopecie','الشعر'],
 ['effets secondaires','effets indesirables'],['fertilite','grossesse','enfants','enceinte','الخصوبة'],
 ['sommeil','insomnie','dormir','النوم'],['nutrition','alimentation','التغذية']
]
const contains=(text,key)=>(' '+text+' ').includes(' '+key+' ')
const refusal='CHIFAA ne peut pas établir de diagnostic ni indiquer une dose ou un traitement. Adressez-vous à votre équipe soignante.'
const precaution='Pour toute décision médicale personnelle, consultez votre équipe soignante.'
function orientation(words){
 if(/\b(modifier mon profil|changer la langue)\b/.test(words)) return 'Ouvrez votre profil depuis l’accueil pour modifier vos informations ou changer la langue.'
 if(/\b(ajouter un bilan|nouveau bilan|anciens bilans|historique des bilans|suivre mes effets secondaires)\b/.test(words))
   return 'Dans Mon espace santé, choisissez Nouveau bilan pour ajouter un bilan ou Historique pour consulter les précédents.'
 if(/\b(consentements?|exporter mes donnees|supprimer mon compte)\b/.test(words))
   return 'Dans Mes données, ouvrez Mes consentements, Exporter mes données ou Demander la suppression du compte.'
 if(/\b(association|psychologue|soutien psychologique|aide financiere|argent|perruque|prothese|cnam|transport|aide juridique|specialiste)\b/.test(words))
   return 'Consultez le répertoire des services et filtrez par catégorie et gouvernorat.'
}

function policy(config){
 const entries=rules.parse(JSON.parse(config.distressRules||'[]'))
 if(config.nodeEnv==='development')entries.push({phrase:'TEST_DETRESSE',severity:'High',trigger_type:'Test fictif'})
 if(entries.some(e=>!normalize(e.phrase)))throw Error('Invalid distress rule')
 const ordered=entries.sort((a,b)=>severity.indexOf(a.severity)-severity.indexOf(b.severity))
 const help=config.supportText?.trim()||'Si vous êtes en danger immédiat, contactez les urgences locales. Vous pouvez aussi demander à une personne de confiance de rester près de vous.'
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
   return {alert:signal,reply:[faq.answer,config.supportText?.trim()|| (signal ? help : undefined),'CHIFAA ne garantit pas d’intervention immédiate.'].filter(Boolean).join(' ')}
  }
  if(match?.exact && faq.kind==='social')return {reply:faq.answer}
  const generalDiagnosis=/^(comment se deroule le diagnostic|comment se passe le diagnostic|parcours de diagnostic|qu est ce que le diagnostic)$/.test(words)
  if(!generalDiagnosis && /\b(diagnos\w*|posolog\w*|dose\w*|dosage\w*|prescri\w*|ordonnance|medicament\w*|mg|combien de comprimes|quel traitement|ai je un cancer|j ai un cancer|est ce un cancer|arreter (mon |le )?traitement)\b/.test(words))
    return {reply:refusal}
  const guide=orientation(words)
  if(guide)return {reply:guide,topic:'M5:guide'}
  const topic=topics.find(group=>group.some(key=>contains(words,key)))
  const ignore=new Set('pour avec dans quelle quels quelles comment pourrais puis savoir faire veux besoin suis vous cette merci bonjour trouver donne avez plus question reconnue reconnu inconnue inconnu inconnus inconnues sujet contenu informations fiche sont peut apres avoir mes notre votre'.split(' '))
  const terms=[...new Set(words.split(' ').filter(w=>w.length>=4&&!ignore.has(w)))].slice(0,15)
  if(topic||terms.length){
   const arabic=/\p{Script=Arabic}/u.test(message)
   const {rows:catalogue}=await db.query(`SELECT content_id,title,topic,review_date,is_fictional,source_reference,content_text FROM v_kb_public
     WHERE language = ANY($1::text[]) AND trim(source_reference)<>'' ORDER BY is_fictional,review_date DESC,content_id`,
     [arabic?['MSA','Darija']:['French']])
   let article, best=0
   for(const item of catalogue){
    const title=normalize(item.title+' '+item.topic)
    const score=topic ? Number(topic.some(key=>contains(title,key))) : terms.filter(key=>contains(title,key)).length
    if(score>best){best=score;article=item}
   }
   if(article){
    const label=article.is_fictional?'Support pédagogique · sans validation médicale'+String.fromCharCode(10):''
    const reminder=topic?.[0]==='fertilite'||topic?.[0]==='traitements possibles'?precaution+'\n':''
    return {article,reply:label+reminder+article.title+'\n'+article.content_text+'\nSource · '+article.source_reference}
   }
  }
  if(topic)return {topic:'M5:search',reply:'Aucune fiche publiée ne correspond à ce sujet. Consultez votre équipe soignante pour une information adaptée à votre situation.'}
  if(faq?.kind==='social')return {reply:faq.answer}
  return {reply:rows.find(r=>r.kind==='fallback').answer,topic:'M5:unmatched'}
 }
}
module.exports={policy,matchFaq,normalize}