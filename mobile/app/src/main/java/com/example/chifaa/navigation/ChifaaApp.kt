package com.example.chifaa.navigation

import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.compose.*
import com.example.chifaa.data.*
import com.example.chifaa.ui.patient.auth.PatientGraph
import com.example.chifaa.ui.welcome.Welcome
import com.example.chifaa.ui.staff.auth.StaffGraph
import kotlinx.coroutines.*
import org.json.JSONObject

@Composable
fun ChifaaApp(){
    val context=LocalContext.current
    val store=remember{SessionStore(context)}
    val initial=remember{store.read()}
    var session by remember{mutableStateOf(initial)}
    var restored by remember{mutableStateOf(initial)}
    val nav=rememberNavController()
    val scope=rememberCoroutineScope()
    val api=remember{ChifaaApi()}
    fun exit(){
        store.clear()
        restored=null
        session=null
        nav.navigate("welcome"){popUpTo(nav.graph.id){inclusive=true}}
    }
    fun save(s:Session){store.save(s);session=s}
    fun revoke(token:String,staff:Boolean){
        scope.launch { runCatching {
            if(staff)api.request("/staff/logout","POST",JSONObject(),token) else api.logout(token)
        } }
    }
    LaunchedEffect(session){
        session?.let {
            delay((it.expires-System.currentTimeMillis()).coerceAtLeast(0))
            if(session==it)exit()
        }
    }
    val start=remember{when(initial?.area){null->"welcome";"patient"->"login";else->"staff"}}
    NavHost(nav,startDestination=start,
        enterTransition={androidx.compose.animation.EnterTransition.None},
        exitTransition={androidx.compose.animation.ExitTransition.None}){
        composable("welcome"){Welcome { route->
            if(nav.currentDestination?.route=="welcome" && session==null){
                nav.navigate(route){popUpTo("welcome"){inclusive=true};launchSingleTop=true}
            }
        }}
        for(route in listOf("register","login"))composable(route){
            PatientGraph(route=="register",restored?.takeIf{it.area=="patient"}?.token,::save,::exit){revoke(it,false)}
        }
        composable("staff"){StaffGraph(api,restored?.takeUnless{it.area=="patient"},::save,::exit){revoke(it,true)}}
    }
}