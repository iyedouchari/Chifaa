const h=React.createElement;
const labels={data:'Gestion des données',clinical:'Révision clinique',safety:'Sécurité',content:'Équipe contenu'};
function App(){
  const [session,set]=React.useState(null),[message,show]=React.useState(''),[busy,wait]=React.useState(false);
  React.useEffect(()=>{
    if(!session)return;
    const timer=setTimeout(()=>{set(null);show('Session expirée');},900000);
    return ()=>clearTimeout(timer);
  },[session]);
  async function call(path,data){
    wait(true);show('');
    try{
      const response=await fetch('/api/v1/staff/'+path,{method:data||path==='logout'?'POST':'GET',
        headers:{'Content-Type':'application/json',Authorization:'Bearer '+session?.access_token},body:JSON.stringify(data)});
      if(!response.ok){set(null);throw Error();}
      if(data)set(await response.json());
      else if(path!=='logout')show('Accès autorisé · '+labels[(await response.json()).section]);
    }catch{show('Connexion ou accès impossible.');}
    finally{if(path==='logout')set(null);wait(false);}
  }
  return h('section',null,session?h('nav',null,h('h2',null,'Mon espace'),
    h('button',{disabled:busy,onClick:()=>call('sections/'+session.section)},labels[session.section]),
    h('button',{disabled:busy,onClick:()=>call('logout')},'Déconnexion')):
    h('form',{onSubmit:e=>{e.preventDefault();call('login',Object.fromEntries(new FormData(e.target)));}},
      h('h2',null,'Connexion'),h('label',null,'Identifiant',h('input',{required:true,name:'login'})),
      h('label',null,'Mot de passe',h('input',{required:true,name:'password',type:'password'})),
      h('button',{disabled:busy},'Se connecter')),h('p',{role:'status'},message));
}
ReactDOM.createRoot(document.getElementById('app')).render(h(App));
