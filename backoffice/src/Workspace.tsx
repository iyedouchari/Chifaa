import {useState,useEffect} from 'react'
import {useQuery,useMutation} from '@tanstack/react-query'
import {ChevronRight,Plus} from 'lucide-react'
import {local,allowed,choices,filters,ids,labels,modules,stale,type Area,type Row,type Session} from './domain'
import {command} from './service'
import {actions,Editor} from './Editor'
const selectors={knowledge:['approval_status','language'],directory:['governorate','service_type'],safety:['severity','event_status'],deletions:[]}
function Warning({row}:{row:Row}){return row.verified_date&&stale(row.verified_date)?<strong className="warn">Vérification de plus de 12 mois</strong>:null}
export function Workspace({area:a,session:s}:{area:Area,session:Session}){
 const [term,search]=useState(''),[selected,select]=useState<Row>({}),[id,open]=useState(''),[action,edit]=useState('')
 useEffect(()=>{window.scrollTo(0,0)},[id,action,a])
 const query=useQuery({queryKey:[s.login,a],queryFn:()=>command(s,a)})
 const mutation=useMutation({mutationFn:(data:Row)=>command(s,a,action,id,data),
 onSuccess:()=>{edit('');open('');query.refetch()}})
 const key=ids[a],rows=query.data||[],row=rows.find(r=>r[key]===id)
 const visible=filters(a,rows,term,selected)
 if(query.isPending)return <p role="status">Chargement…</p>
 if(query.isError)return <section className="panel"><h1>{modules[a]}</h1><h2>Service indisponible</h2><p>Vérifiez la connexion et la disponibilité de cette API.</p><button onClick={()=>query.refetch()}>Réessayer</button></section>
 return <>
 <div className="line"><h1>{modules[a]}</h1>
 {!action&&!id&&allowed(s.section,a,'create')&&<button onClick={()=>edit('create')}><Plus size={18}/>Créer</button>}
 {id&&!action&&<button className="outline" onClick={()=>open('')}>Retour à la liste</button>}</div>
 {mutation.isSuccess&&!action&&<p role="status">Modification enregistrée.</p>}
 {mutation.isError&&<p role="alert">Échec de la demande. Vérifiez les informations et réessayez.</p>}
 {action?<Editor area={a} row={action==="update"?{...row,reviewer_id:row?.reviewer_id||s.staff_id||""}:row||{}} action={action} busy={mutation.isPending} save={v=>mutation.mutate(v)} cancel={()=>edit('')}/>:
 row?<section className="panel"><small>{id}</small><h2>{row.title||row.org_name||row.trigger_type||'Suppression de compte'}</h2><Warning row={row}/>
 {row.queue&&<strong>En attente de revue clinique</strong>}
 <dl>{Object.keys(labels).filter(k=>row[k]).map(k=><div key={k}><dt>{labels[k]}</dt><dd>{local(row[k])}</dd></div>)}
 {row.resolved_at&&<div><dt>Délai de résolution</dt><dd>{Math.round((Date.parse(row.resolved_at)-Date.parse(row.flagged_at))/60000)} min</dd></div>}</dl>
 <div className="line">{Object.keys(actions).filter(k=>k!=='create'&&(!row.reviewer_id||row.reviewer_id===s.staff_id)&&allowed(s.section,a,k,row)).map(k=><button key={k} onClick={()=>edit(k)}>{actions[k]}</button>)}</div></section>:
 <>
 <section className="filters"><label>Recherche<input type="search" placeholder="Nom, référence…" value={term} onChange={e=>search(e.target.value)}/></label>
 {selectors[a].map(k=><label key={k}>{labels[k]}<select value={selected[k]||""} onChange={e=>select({...selected,[k]:e.target.value})}><option value="">Tous</option>{choices[k].map(v=><option key={v} value={v}>{local(v)}</option>)}</select></label>)}</section>
 <section className="panel list">{!visible.length&&<p>Aucun résultat</p>}{visible.map(r=><button key={r[key]} onClick={()=>{open(r[key]);mutation.reset()}}>
 <span><small>{r[key]}</small><b>{r.title||r.org_name||local(r.severity)||'Suppression de compte'}</b><small>{r.topic||local(r.governorate)||r.flagged_at||r.received_at}</small><Warning row={r}/></span>
 <em data-state={r.severity||r.approval_status||r.event_status}>{r.queue?'En revue':local(r.approval_status||r.service_type||r.event_status)||(r.closed_at?'Clôturée':'À traiter')}</em><ChevronRight size={18}/></button>)}</section></>}
 </>
}