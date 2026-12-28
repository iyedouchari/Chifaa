import {useState} from 'react'
import {useForm} from 'react-hook-form'
import {local,article,articleFields,choices,labels,languages,organisation,orgFields,today,type Area,type Row} from './domain'
export const actions:Row={create:'Créer',version:'Nouvelle version',edit:'Modifier',submit:'Envoyer en revue',approve:'Approuver',retire:'Retirer',verify:'Vérifier',update:'Attribuer ou traiter',close:'Clôturer'}
export function Editor({area,row,action,busy,cancel,save}:{area:Area,row:Row,action:string,busy:boolean,cancel:()=>void,save:(data:Row)=>void}){
 const defaults={...row,review_date:today(),verified_date:row.verified_date||today(),content_version:action==='version'?'v'+(Number(row.content_version.slice(1).split('.')[0])+1)+'.0':row.content_version||'v1.0',reviewer_id:row.reviewer_id||''}
 const [erase,setErase]=useState(false)
 const transitions:Record<string,string[]>={'Open':['Open','In progress'],'In progress':['In progress','Resolved'],Resolved:['Resolved','Closed']}
 const [spoken,setSpoken]=useState<string[]>(row.languages?.split(', ')||[])
 const {register,handleSubmit}=useForm<Row>({defaultValues:defaults})
 const [error,setError]=useState('')
 const fields:Record<string,string[]>={approve:['review_date','expiry_date'],verify:['verification_method'],update:['reviewer_id','event_status','action_taken','referral_outcome'],close:['outcome'],submit:[],retire:[]}
 const keys=fields[action]??(area==='knowledge'?articleFields:orgFields)
 function submit(values:Row){
  const body=Object.fromEntries(keys.map(k=>[k,values[k]?.trim()]))
  if(area==='directory'&&action!=='verify')body.languages=spoken.join(', ')
  if(!fields[action]){
   const valid=(area==='knowledge'?article:organisation).safeParse({...body,languages:body.languages?.split(', ').filter(Boolean)})
   if(!valid.success){setError('Valeur incorrecte · '+labels[String(valid.error.issues[0].path[0])]);return}
   if(action==='version'&&body.content_version===row.content_version){setError('Changez la version.');return}
  }
  if(action==='approve'&&(body.expiry_date<=today()||body.review_date>today())){setError('Vérifiez les dates de revue et d’expiration.');return}
  if(action==='update'){
   for(const k of ['action_taken','referral_outcome'])if(!body[k])delete body[k]
   if(['Resolved','Closed'].includes(body.event_status)&&!body.action_taken){setError('Une action doit être indiquée avant résolution.');return}
  }
  if(keys.some(k=>!body[k]&&!['action_taken','referral_outcome'].includes(k))){setError('Complétez les champs.');return}
  if(action==='close'&&erase){
   if(!window.confirm('Supprimer définitivement ce compte et toutes ses données associées ? Cette action est irréversible.'))return
   body.delete_account='yes'
  }
  save(body)
 }
 return <form className="panel" onSubmit={handleSubmit(submit)}>
 <h2>{actions[action]} · {row.title||row.org_name||row.request_id||local(row.severity)||'Nouvelle fiche'}</h2>
 {action==='retire'&&<p>Confirmer le retrait de la bibliothèque ?</p>}
 {action==='approve'&&<p>La revue sera signée par votre compte.</p>}
 {action==='close'&&<fieldset><legend>Traitement de la demande</legend><label><input type="checkbox" checked={erase} onChange={e=>setErase(e.target.checked)}/>Supprimer définitivement le compte</label><p>Sans cette sélection, seule la demande est clôturée. Ne saisissez aucune donnée personnelle dans le résultat.</p></fieldset>}
 <div className="fields">{keys.map(k=>k==='languages'?<fieldset key={k}><legend>Langues</legend>{languages.map(lang=><label key={lang}><input type="checkbox" checked={spoken.includes(lang)} onChange={e=>setSpoken(e.target.checked?[...spoken,lang]:spoken.filter(l=>l!==lang))}/>{local(lang)}</label>)}</fieldset>:<label key={k}>{labels[k]}
 {choices[k]?<select {...register(k)} required={!['action_taken','referral_outcome'].includes(k)}><option value="">Choisir</option>{(k==='event_status'?transitions[row.event_status]:choices[k]).map(v=><option key={v} value={v}>{local(v)}</option>)}</select>:
 k==='outcome'||k==='content_text'?<textarea rows={5} required {...register(k)}/>:
 <input {...register(k)} type={k.endsWith('_date')?'date':'text'} maxLength={k==='reviewer_id'?10:undefined} required placeholder={k==='content_version'?'v1.0':k==='source_type'?'Type de référence':k==='contact_phone'?'+216 …':''}/>}</label>)}</div>
 {error&&<p role="alert">{error}</p>}
 <div className="line"><button disabled={busy}>Confirmer</button><button className="outline" type="button" onClick={cancel}>Annuler</button></div></form>
}