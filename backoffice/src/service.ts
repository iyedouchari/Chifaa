import axios from 'axios'
import {roles,type Session,type Area,type Row} from './domain'
const http=axios.create({baseURL:import.meta.env.VITE_API_URL||'/api/v1',timeout:12000})
const headers=(s:Session)=>({Authorization:'Bearer '+s.access_token})
export async function login(login:string,password:string):Promise<Session>{
 const {data}=await http.post('/staff/login',{login,password})
 if(!Object.hasOwn(roles,data.section)||!data.access_token)throw Error()
 const s={...data,login}
 const info=await http.get('/staff/sections/'+s.section,{headers:headers(s)})
 s.staff_id=info.data.staff_id
 return s
}
export async function logout(s:Session){
 await http.post('/staff/logout',{}, {headers:headers(s)})
}
export async function command(s:Session,a:Area,action='list',id='',body:Row={}):Promise<Row[]>{
 const url='/staff/'+a,config={headers:headers(s)}
 if(action==='list')return (await http.get(url,config)).data.items.map((r:Row)=>Array.isArray(r.languages)?{...r,languages:r.languages.join(', ')}:r)
 const payload=action==='close'?{outcome:body.outcome,delete_account:body.delete_account==='yes'}:
  body.languages?{...body,languages:body.languages.split(', ')}:body
 await http.post(url+(id?'/'+id:'')+'/'+action,payload,config)
 return []
}