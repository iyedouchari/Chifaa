import {z} from 'zod'
export const roles={data:'Data steward',clinical:'Clinical reviewer',safety:'Safety reviewer',content:'Content team'}
export type Role=keyof typeof roles
export const modules={knowledge:'Bibliothèque',directory:'Annuaire',safety:'Alertes',deletions:'Demandes de suppression'}
export type Area=keyof typeof modules
export const rights:Record<Role,Area[]>={data:['deletions'],clinical:['knowledge'],content:['knowledge','directory'],safety:['safety']}
export type Row=Record<string,string>
export type Session={access_token:string,section:Role,login:string,staff_id?:string}
export const today=()=>new Date().toISOString().slice(0,10)
export const stale=(date:string)=>{const cutoff=new Date();cutoff.setUTCFullYear(cutoff.getUTCFullYear()-1);return date<cutoff.toISOString().slice(0,10)}
export const languages=['French','MSA','Darija']
export const gov='11 12 13 14 21 22 23 31 32 33 34 41 42 43 51 52 53 61 71 72 73 81 82 83'.split(' ').map(n=>'TN-'+n)
const names='Tunis|Ariana|Ben Arous|La Manouba|Nabeul|Zaghouan|Bizerte|Béja|Jendouba|Le Kef|Siliana|Kairouan|Kasserine|Sidi Bouzid|Sousse|Monastir|Mahdia|Sfax|Gafsa|Tozeur|Kébili|Gabès|Médenine|Tataouine'.split('|')
const display:Row={'Clinically approved':'Approuvé','Draft':'Brouillon','Retired':'Retiré','Clinical reviewer':'Relecture clinique','Content team':'Équipe contenu','Safety reviewer':'Sécurité','Data steward':'Gestion des données','Open':'Ouvert','In progress':'En cours','Closed':'Clôturé','Resolved':'Résolu','Critical':'Critique','High':'Élevé','Low':'Faible','Medium':'Moyen','French':'Français','MSA':'Arabe standard','Peers':'Entraide','Psychological':'Psychologie','Legal':'Juridique','Financial':'Finances','Oncology':'Oncologie','Fertility':'Fertilité','CNAM support':'Accompagnement CNAM','Prosthetics and wigs':'Prothèses et perruques','Site visit':'Visite','Partner confirmation':'Partenaire','Phone call':'Appel','Paid':'Payant','Free':'Gratuit','Covered by CNAM':'Couvert par la CNAM','Unknown':'Inconnu','Expert opinion':'Avis expert','Moderate':'Modéré','Applies':'Applicable','Needs adaptation':'À adapter','Not applicable':'Non applicable','Resource shared':'Ressource partagée','Human contacted':'Contact humain','Referral':'Orientation','None needed':'Aucune action requise','Contacted':'Contacté','Attended':'Présent','Declined':'Refusé'}
export const local=(v:string)=>names[gov.indexOf(v)]||display[v]||v
export const categories=['Oncology','Psychological','Legal','Fertility','Financial','Peers','Prosthetics and wigs','Transport','CNAM support']
export const approved='Clinically approved'
export const severity=['Critical','High','Medium','Low']
export const statuses=['Open','In progress','Resolved','Closed']
export const labels:Row={title:'Titre',topic:'Thème',content_text:'Texte',language:'Langue',source_type:'Type de source',source_reference:'Référence',evidence_level:'Niveau de preuve',review_date:'Date de revue',expiry_date:'Expiration',content_version:'Version',clinical_reviewer:'Relecteur',local_applicability:'Applicabilité',approval_status:'Statut',superseded_by:'Remplacé par',org_name:'Nom',service_type:'Catégorie',governorate:'Gouvernorat',address:'Adresse',contact_phone:'Téléphone',languages:'Langues',cost:'Coût',verified_date:'Dernière vérification',verification_method:'Méthode',severity:'Gravité',trigger_type:'Déclencheur',event_status:'Statut',flagged_at:'Signalée le',reviewer_id:'Responsable',action_taken:'Action',resolved_at:'Résolution',referral_outcome:'Orientation',received_at:'Reçue le',closed_at:'Clôturée le',outcome:'Résultat',handled_by:'Traité par'}
export const choices:Record<string,string[]>={language:languages,evidence_level:['High','Moderate','Low','Expert opinion'],local_applicability:['Applies','Needs adaptation','Not applicable'],service_type:categories,governorate:gov,cost:['Free','Covered by CNAM','Paid','Unknown'],verification_method:['Phone call','Site visit','Partner confirmation'],event_status:statuses,severity,action_taken:['Resource shared','Human contacted','Referral','None needed'],referral_outcome:['Contacted','Attended','Declined','Unknown','N/A'],approval_status:['Draft',approved,'Retired']}
export const articleFields='title topic content_text language source_type source_reference evidence_level local_applicability content_version expiry_date'.split(' ')
export const orgFields='org_name governorate service_type address contact_phone languages cost verified_date verification_method'.split(' ')
const text=z.string().trim().min(1)
export const article=z.object({title:text.max(200),topic:text.max(50),content_text:text,language:z.enum(languages),source_type:text.max(25),source_reference:text,evidence_level:z.enum(choices.evidence_level),local_applicability:z.enum(choices.local_applicability),content_version:text.max(10).regex(/^v\d+\.\d+$/),expiry_date:z.iso.date().refine(d=>d>today())})
export const organisation=z.object({org_name:text.max(200),governorate:z.enum(gov),service_type:z.enum(categories),address:text,contact_phone:text.max(20).regex(/^\+?[0-9 ]{8,20}$/),languages:z.array(z.enum(languages)).min(1),cost:z.enum(choices.cost),verified_date:z.iso.date().refine(d=>d<=today()),verification_method:z.enum(choices.verification_method)})
export function filters(area:Area,rows:Row[],query:string,selected:Row){
 const list=rows.filter(r=>Object.values(r).join(' ').toLowerCase().includes(query.trim().toLowerCase())&&Object.entries(selected).every(([k,v])=>!v||r[k]===v))
 return area==='safety'?list.sort((a,b)=>severity.indexOf(a.severity)-severity.indexOf(b.severity)):list
}
export const ids={knowledge:'content_id',directory:'org_id',safety:'event_id',deletions:'request_id'}
export function allowed(role:Role,area:Area,action:string,row?:Row){
 if(!rights[role].includes(area))return false
 if(action==='list')return true
 if(area==='knowledge'){
  if(role==='clinical')return action==='approve'?row?.approval_status==='Draft'&&row.queue==='review':action==='retire'&&row?.approval_status===approved
  return action==='create'||(action==='version'&&row?.approval_status===approved&&!row.superseded_by&&!row.has_revision)||(['edit','submit'].includes(action)&&row?.approval_status==='Draft'&&!row.queue)
 }
 if(area==='directory')return ['create','edit','verify'].includes(action)
 if(area==='safety')return action==='update'&&row?.event_status!=='Closed'
 return action==='close'&&!row?.closed_at
}
