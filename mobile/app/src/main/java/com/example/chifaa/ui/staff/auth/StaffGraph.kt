package com.example.chifaa.ui.staff.auth

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.chifaa.data.*
import com.example.chifaa.ui.staff.home.*
import kotlinx.coroutines.*
import org.json.JSONObject

@Composable
fun StaffGraph(api:ChifaaApi,restored:Session?,save:(Session)->Unit,exit:()->Unit,revoke:(String)->Unit){
    var session by remember { mutableStateOf<Session?>(null) }
    var members by remember { mutableStateOf(emptyList<JSONObject>()) }
    var staffId by remember { mutableStateOf("") }
    var login by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var area by remember { mutableStateOf("") }
    var busy by remember{mutableStateOf(false)}
    var error by remember{mutableStateOf("")}
    val scope=rememberCoroutineScope()
    fun connect(old:Session?){
        if(busy)return
        busy=true
        error=""
        scope.launch {
            try {
                val candidate=old?:api.request("/staff/login","POST",JSONObject()
                    .put("login",login.trim()).put("password",password)).let {
                    Session(it.getString("section"),it.getString("access_token"))
                }
                require(candidate.area in rights)
                val info=api.request("/staff/sections/"+candidate.area,token=candidate.token)
                require(info.getString("section")==candidate.area)
                members=info.optJSONArray("accounts")?.let { rows ->
                    List(rows.length()){ rows.getJSONObject(it) }
                }.orEmpty()
                staffId=info.getString("staff_id")
                save(candidate)
                session=candidate
                login=""
            }catch(e:CancellationException){throw e}
            catch(e:ApiFailure){if(old!=null)exit() else error="Identifiant ou mot de passe incorrect."}
            catch(e:Exception){error="Connexion impossible. Vérifiez le réseau."}
            finally{password="";busy=false}
        }
    }
    LaunchedEffect(Unit){ if(restored!=null)connect(restored) }
    BackHandler(enabled=session!=null && area.isEmpty()) { session?.let { revoke(it.token);exit() } }
    BackHandler(enabled=session==null) { if(!busy)exit() }
    val scroll=rememberScrollState()
    LaunchedEffect(area,session){scroll.scrollTo(0)}
    val accent = teamColor(session?.area.orEmpty())
    MaterialTheme(colorScheme=MaterialTheme.colorScheme.copy(primary=accent, onPrimary=androidx.compose.ui.graphics.Color.White)) {
    Surface(color=androidx.compose.ui.graphics.Color(0xFFF8F7FA)) {
        Column(Modifier.fillMaxSize().safeDrawingPadding().imePadding().verticalScroll(scroll)
            .padding(22.dp),verticalArrangement=Arrangement.spacedBy(14.dp)){
            val active=session
            if(active==null){
                TeamHeader("Espace équipe", "Connexion professionnelle", accent)
                if(busy)LinearProgressIndicator(Modifier.fillMaxWidth())
                if(error.isNotEmpty())Text(error,color=MaterialTheme.colorScheme.error)
                if(restored==null){
                    OutlinedTextField(login,{login=it},Modifier.fillMaxWidth(),label={Text("Identifiant")},singleLine=true)
                    OutlinedTextField(password,{password=it},Modifier.fillMaxWidth(),label={Text("Mot de passe")},
                        visualTransformation=PasswordVisualTransformation(),singleLine=true)
                    Button({connect(null)},Modifier.fillMaxWidth(),enabled=!busy&&login.isNotBlank()&&password.isNotEmpty()){Text("Se connecter")}
                }else if(!busy)Button({connect(restored)}){Text("Réessayer")}
                TextButton(exit,enabled=!busy){Text("Retour à l’accueil")}
            }else if(area.isEmpty()){
                TeamHeader(roles.getValue(active.area), "Espace équipe   ·   ${staffLabel(staffId)}", accent)
                if (active.area != "admin") Text("Mes outils", style=MaterialTheme.typography.titleLarge)
                if(active.area=="admin"){
                    Text("Comptes de l’équipe",style=MaterialTheme.typography.titleLarge)
                    members.forEach { member ->
                        Card(Modifier.fillMaxWidth()){
                            Column(Modifier.padding(14.dp)){
                                Text(member.getString("login"),style=MaterialTheme.typography.titleMedium)
                                Text(member.getString("role")+" · "+if(member.getBoolean("active")) "Actif" else "Inactif")
                            }
                        }
                    }
                }
                rights.getValue(active.area).forEach { key->
                    TeamModule(key,active.area) { area=key }
                }
                OutlinedButton({revoke(active.token);exit()},Modifier.fillMaxWidth()){Text("Se déconnecter")}
            }else if(area in rights.getValue(active.area)){
                Workspace(api,active,staffId,area,{area=""},exit,scroll)
            }
        }
    }
}
}
