import {useEffect,useState} from 'react'
import {createRoot} from 'react-dom/client'
import {BrowserRouter,Routes,Route,NavLink,Navigate,useNavigate} from 'react-router-dom'
import {QueryClient,QueryClientProvider} from '@tanstack/react-query'
import {BookOpen,MapPin,Shield,FolderLock,LogOut,Flower2} from 'lucide-react'
import axios from 'axios'
import {login,logout} from './service'
import {local,rights,roles,modules,type Session,type Area} from './domain'
import {Workspace} from './Workspace'
import './style.css'
const client=new QueryClient({defaultOptions:{queries:{retry:false,refetchOnWindowFocus:false}}})
const icons={knowledge:BookOpen,directory:MapPin,safety:Shield,deletions:FolderLock}
const brand=<div className="brand"><Flower2 size={33}/>CHIFAA</div>
function App(){
 const [s,set]=useState<Session>(),[error,show]=useState(''),[busy,wait]=useState(false)
 const navigate=useNavigate()
 useEffect(()=>{
  if(!s)return
  function expire(){client.clear();set(undefined);show('Session expirée. Reconnectez-vous.')}
  const timer=setTimeout(expire,900000)
  function check(e:unknown){if(axios.isAxiosError(e)&&e.response?.status===401)expire()}
  const q=client.getQueryCache().subscribe(e=>check(e.query.state.error))
  const m=client.getMutationCache().subscribe(e=>check(e.mutation?.state.error))
  return ()=>{clearTimeout(timer);q();m()}
 },[s])
 if(!s)return <main className="login"><form className="panel" onSubmit={async e=>{
 e.preventDefault();const form=new FormData(e.currentTarget);wait(true);show('')
 try{const session=await login(String(form.get('login')),String(form.get('password')));set(session);if(location.pathname==='/')navigate('/'+rights[session.section][0])}
 catch{show('Connexion refusée. Vérifiez vos identifiants et le service.')}finally{wait(false)}
 }}>{brand}<h1>Espace équipe</h1><p>Accès réservé au personnel autorisé.</p>
 <label>Identifiant<input required name="login" autoComplete="username"/></label><label>Mot de passe<input required name="password" type="password" autoComplete="current-password"/></label>
 {error&&<p role="alert">{error}</p>}<button disabled={busy}>{busy?'Connexion…':'Se connecter'}</button></form></main>
 const links=rights[s.section]
 return <div className="shell"><aside>{brand}<nav>{links.map(k=>{const Icon=icons[k];return <NavLink key={k} to={'/'+k}><Icon size={19}/>{modules[k]}</NavLink>})}</nav></aside>
 <main><header><div><b>{s.login}</b> · {local(roles[s.section])}</div>
 <button className="outline" onClick={()=>{logout(s).catch(()=>show('Session locale fermée. Serveur indisponible.'));set(undefined);client.clear();navigate('/')}}><LogOut size={16}/>Déconnexion</button></header>
 <Routes><Route path="/" element={<Navigate to={'/'+links[0]}/>}/>
 {(Object.keys(modules) as Area[]).map(k=><Route key={k} path={'/'+k} element={links.includes(k)?<Workspace key={k} area={k} session={s}/>:<h1>Accès refusé</h1>}/>)}
 <Route path="*" element={<h1>Page introuvable</h1>}/></Routes></main></div>
}
createRoot(document.getElementById('root')!).render(<BrowserRouter basename={import.meta.env.BASE_URL}><QueryClientProvider client={client}><App/></QueryClientProvider></BrowserRouter>)