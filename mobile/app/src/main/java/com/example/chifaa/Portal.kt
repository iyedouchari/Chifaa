package com.example.chifaa

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.Canvas
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.graphics.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.sp
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.foundation.BorderStroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.res.*
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalContext
import com.example.chifaa.data.*
import org.json.*

import androidx.navigation.compose.*

typealias Runner = (suspend () -> Unit) -> Unit
@Composable
fun Portal(vm:PatientViewModel,token:String,health:Boolean,busy:Boolean,run:Runner,
           requested:String,consume:()->Unit,onRoute:(String)->Unit,changeLanguage:()->Unit,
           displayName:String,onNavigate:()->Unit,openHealth:()->Unit, profile:@Composable ()->Unit,
           version:String,consentText:(String)->String,onConsent:(String,Boolean)->Unit) {
    val nav=rememberNavController()
    val entry by nav.currentBackStackEntryAsState()
    val currentNavigate by rememberUpdatedState(onNavigate)
    LaunchedEffect(entry?.id) { if(entry!=null)currentNavigate() }
    var sourceId by remember { mutableStateOf("") }
    fun go(route:String) {
        if(route=="library")sourceId=""
        if(route=="health") { openHealth(); return }
        nav.navigate(route){popUpTo("home"){inclusive=false};launchSingleTop=true}
    }
    LaunchedEffect(entry?.id,requested) {
        if(entry!=null) {
            if(requested.isNotEmpty()) { go(requested); consume() }
            else onRoute(entry?.destination?.route ?: "home")
        }
    }
    val api=vm.repository.api
    val destinations=mapOf("library" to R.string.library,"chat" to R.string.chat,"directory" to R.string.directory,
        "privacy" to R.string.privacy,"profile" to R.string.profile_title)
    NavHost(navController=nav,startDestination="home"){
        composable("home"){
            RoseHome(displayName,health,busy,changeLanguage,::go)
        }
        composable("quiz"){
            val ar=LocalLayoutDirection.current==LayoutDirection.Rtl
            var result by remember { mutableStateOf<Boolean?>(null) }
            Column(verticalArrangement=Arrangement.spacedBy(16.dp)){
                TextButton({nav.popBackStack()}){Text(stringResource(R.string.back))}
                Text(if(ar)"أين تجدين مصادر البطاقات؟" else "Où retrouver les sources d’une fiche ?",style=MaterialTheme.typography.titleLarge)
                listOf(R.string.library,R.string.directory).forEach { id ->
                    OutlinedButton({result=id==R.string.library},Modifier.fillMaxWidth()){Text(stringResource(id))}
                }
                result?.let { ok ->
                    Text(if(ok)if(ar)"إجابة صحيحة" else "Bravo ! La source figure sous le contenu de la fiche."
                        else if(ar)"حاولي مجددًا" else "Essayez encore.")
                    if(ok)Button({go("library")}){Text(stringResource(R.string.library))}
                }
            }
        }
        destinations.forEach { (route,label)->
            composable(route){
                Column(verticalArrangement=Arrangement.spacedBy(12.dp)){
                    val back=androidx.activity.compose.LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher
                    TextButton(enabled=!busy,onClick={back?.onBackPressed()}){Text(if(LocalLayoutDirection.current==LayoutDirection.Rtl)"→  " else "←  "); Text(stringResource(R.string.back))}
                    if(route!="profile") Text(stringResource(label),style=MaterialTheme.typography.headlineSmall,fontWeight=FontWeight.Bold)
                    when(route){
                        "profile"->profile()
                        "library","directory"->{
                            Browse(vm,token,route=="library",run,busy,if(route=="library")sourceId else "")
                        }
                        "chat"->if(health) Chat(api,token,run,busy,openSheet={id->sourceId=id;nav.navigate("library")}){ nav.navigate("directory") }
                        else {
                            Text(stringResource(R.string.chat_consent))
                            Button(onClick={nav.navigate("privacy"){popUpTo("home")}}){Text(stringResource(R.string.privacy))}
                        }
                        "privacy"->Privacy(api,token,run,busy,version,consentText,onConsent,onNavigate)
                    }
                }
            }
        }
    }
}
private val berry=Color(0xFF95305A)
private val raspberry=Color(0xFFB51150)
internal val blush=Color(0xFFFBE0EA)
internal val pill=RoundedCornerShape(50)
internal val panelShape=RoundedCornerShape(19.dp)
private val sunset=Brush.linearGradient(listOf(Color(0xFF82113F),Color(0xFFD62969)))

@Composable
internal fun PatientTabs(active:String,health:Boolean,busy:Boolean,go:(String)->Unit){
    val ar=LocalLayoutDirection.current==LayoutDirection.Rtl
    val routes=listOf("home","health","library","directory","privacy")
    val names=if(ar)listOf("الرئيسية","صحتي","المكتبة","الدليل","بياناتي")
        else listOf("Accueil","Santé","Fiches","Annuaire","Données")
    val icons=listOf(R.drawable.ic_home,R.drawable.ic_heart,R.drawable.ic_library,R.drawable.ic_directory,R.drawable.ic_privacy)
    Surface(color=Color.White,shadowElevation=5.dp){
        Row(Modifier.fillMaxWidth().navigationBarsPadding().padding(vertical=5.dp)){
            routes.forEachIndexed { i,route ->
                if(route!="health"||health) Surface(onClick={go(route)},enabled=!busy,
                    modifier=Modifier.weight(1f),color=Color.Transparent,shape=panelShape){
                    Column(Modifier.padding(vertical=7.dp),horizontalAlignment=Alignment.CenterHorizontally){
                        Icon(painterResource(icons[i]),null,Modifier.size(21.dp),tint=raspberry)
                        Text(names[i],fontSize=11.sp,fontWeight=if(route==active)FontWeight.Bold else FontWeight.Normal,
                            color=raspberry,maxLines=1)
                    }
                }
            }
        }
    }
}

@Composable
internal fun TileIcon(icon:Int){
    Surface(shape=RoundedCornerShape(12.dp),color=blush){
        Icon(painterResource(icon),null,Modifier.padding(10.dp).size(21.dp),tint=berry)
    }
}

@Composable
private fun RoseHome(name:String,health:Boolean,busy:Boolean,switchLanguage:()->Unit,go:(String)->Unit){
    val ar=LocalLayoutDirection.current==LayoutDirection.Rtl
    val welcome=if(name.isBlank())stringResource(R.string.home_title) else stringResource(R.string.personal_welcome,name.substringBefore(' '))
    val directoryLabel = stringResource(R.string.directory)
    val profileLabel = stringResource(R.string.profile_title)
    val steps = listOf(
        Triple("health", stringResource(R.string.space), if(ar) "تسجيل تقييم اليوم" else "Noter mon bilan du jour"),
        Triple("library", stringResource(R.string.library), if(ar) "بطاقة لي" else "Une fiche pour moi"),
        Triple("chat", stringResource(R.string.chat), if(ar) "لديك سؤال؟" else "Une question ?"),
        Triple("directory", directoryLabel, if(ar) "البحث عن دعم" else "Trouver un soutien"),
    ).filter { health || it.first != "health" }
    val icons = mapOf("health" to R.drawable.ic_heart, "library" to R.drawable.ic_library,
        "chat" to R.drawable.ic_chat, "directory" to R.drawable.ic_directory)
    val header = RoundedCornerShape(22.dp, 22.dp, 44.dp, 22.dp)
    val motto = if(ar) "خطوة صغيرة كل مرة. مسارك اليوم، على وتيرتك."
        else "Un petit pas à la fois. Votre chemin du jour, à votre rythme."
    Column(Modifier.padding(top=12.dp)) {
        Column(Modifier.fillMaxWidth().shadow(10.dp,header,spotColor=raspberry).clip(header)
            .background(sunset).padding(horizontal=18.dp,vertical=12.dp)) {
            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,
                horizontalArrangement=Arrangement.SpaceBetween) {
                Text("C H I F A A",color=Color.White,fontSize=13.sp,fontWeight=FontWeight.Bold)
                Surface(onClick=switchLanguage, enabled=!busy, shape=pill, color=Color.Transparent,
                    border=BorderStroke(1.dp, Color.White.copy(alpha=.6f))) {
                    Text("FR | عربي",Modifier.padding(horizontal=10.dp,vertical=4.dp),
                        color=Color.White,fontSize=12.sp,lineHeight=18.sp)
                }
            }
            Row(verticalAlignment=Alignment.CenterVertically) {
                Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(5.dp)) {
                    Text(welcome,color=Color.White,fontSize=25.sp,lineHeight=30.sp,fontWeight=FontWeight.Bold)
                    Text(motto,color=Color.White,fontSize=14.sp,lineHeight=20.sp)
                }
                Icon(painterResource(R.drawable.ic_brand),null,Modifier.size(68.dp),tint=Color(0xFFFFCEE0))
            }
        }
        Spacer(Modifier.height(12.dp))
        Box(Modifier.fillMaxWidth()){
            Canvas(Modifier.matchParentSize()){
                val h=size.height/steps.size
                val dots=PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(),8.dp.toPx()))
                fun x(i:Int):Float {
                    val d=if(i%2==0)32.dp.toPx() else size.width*.28f+32.dp.toPx()
                    return if(ar)size.width-d else d
                }
                val path=Path().apply{
                    moveTo(x(0),h/2)
                    for(i in 1 until steps.size)cubicTo(x(i-1),h*i,x(i),h*i,x(i),h*(i+.5f))
                }
                drawCircle(Color(0xFFFFD7E3), size.width*.30f, Offset(if(ar)0f else size.width,h*1.6f))
                drawCircle(blush,size.width*.27f,Offset(if(ar)size.width else 0f,size.height-h))
                drawPath(path,Color(0xFFFFACC9),style=androidx.compose.ui.graphics.drawscope.Stroke(width=11.dp.toPx()))
                drawPath(path,Color.White,style=androidx.compose.ui.graphics.drawscope.Stroke(width=2.dp.toPx(),pathEffect=dots))
            }
            Column(Modifier.heightIn(min=(102 * steps.size).dp).height(IntrinsicSize.Min)){
                steps.forEachIndexed { i,(route,title,hint) ->
                    Row(Modifier.fillMaxWidth().weight(1f).heightIn(min=102.dp),
                        verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)){
                        if(i%2==1) Spacer(Modifier.fillMaxWidth(.28f))
                        Surface(onClick={go(route)},enabled=!busy,shape=CircleShape,
                            color=when(route){
                                "health" -> raspberry
                                else -> Color.White
                            },border=BorderStroke(2.dp,raspberry)){
                            Icon(painterResource(icons.getValue(route)),null,Modifier.size(64.dp).padding(20.dp),
                                tint=if(route=="health") Color.White else raspberry)
                        }
                        Surface(onClick={go(route)},enabled=!busy,shape=panelShape,color=Color.White,shadowElevation=4.dp,
                            modifier=if(route=="directory") Modifier.semantics { contentDescription = directoryLabel } else Modifier){
                            Column(Modifier.padding(horizontal=12.dp,vertical=9.dp)){
                                Text(title,fontSize=15.sp,lineHeight=20.sp,fontWeight=FontWeight.Bold,color=Color(0xFF392630))
                                Text(hint,fontSize=12.sp,lineHeight=17.sp,color=Color(0xFF785F6A))
                            }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min),horizontalArrangement=Arrangement.spacedBy(12.dp)) {
            Surface(onClick={go("quiz")},enabled=!busy,shape=panelShape,shadowElevation=4.dp,
                modifier=Modifier.weight(1f).fillMaxHeight()) {
                Column(Modifier.background(sunset).padding(12.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(5.dp)) {
                        Icon(painterResource(R.drawable.ic_quiz),null,Modifier.size(20.dp),tint=Color.White)
                        Text(if(ar)"مسابقة" else "Quiz",color=Color.White,fontWeight=FontWeight.Bold)
                    }
                    Text(if(ar)"تحدّي اليوم" else "Testez vos connaissances",color=Color.White,style=MaterialTheme.typography.bodySmall)
                    Spacer(Modifier.weight(1f))
                    HomeLabel(if(ar)"ابدئي" else "Jouer",Color.White)
                }
            }
            Surface(onClick={go("profile")},enabled=!busy,shape=panelShape,shadowElevation=4.dp,
                color=Color.White,modifier=Modifier.weight(1f).fillMaxHeight()) {
                Column(Modifier.padding(12.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(7.dp)) {
                        Surface(onClick={go("profile")},enabled=!busy,shape=CircleShape,color=blush,
                            modifier=Modifier.size(40.dp).semantics { contentDescription = profileLabel }) {
                            PatientAvatar(name,compact=true)
                        }
                        Text(profileLabel,style=MaterialTheme.typography.titleSmall,fontWeight=FontWeight.Bold)
                    }
                    if(name.isNotBlank())Text(name,style=MaterialTheme.typography.bodySmall)
                    Spacer(Modifier.weight(1f))
                    HomeLabel(if(ar)"عرض ملفي" else "Voir mon profil",blush)
                }
            }
        }
    }
}

@Composable
private fun HomeLabel(text:String,fill:Color) {
    Box(Modifier.fillMaxWidth().background(fill,pill).padding(horizontal=5.dp,vertical=10.dp),
        contentAlignment=Alignment.Center) {
        Text(text,color=raspberry,fontSize=13.sp,lineHeight=18.sp,fontWeight=FontWeight.Bold)
    }
}

@Composable
internal fun PatientAvatar(name: String, compact: Boolean = false) {
    val initial = name.trim().takeIf { it.isNotEmpty() }?.let {
        it.substring(0, it.offsetByCodePoints(0, 1)).uppercase()
    }
    val ink = if (compact) raspberry else Color.White
    Box(Modifier.size(if (compact) 60.dp else 88.dp).background(
        if (compact) Color.Transparent else raspberry, CircleShape), contentAlignment=Alignment.Center) {
        if (initial == null) Icon(painterResource(R.drawable.ic_profile), null, Modifier.size(if(compact) 26.dp else 38.dp), tint=ink)
        else Text(initial, color=ink, fontSize=if(compact) 22.sp else 34.sp, fontWeight=FontWeight.Bold)
    }
}

@Composable
internal fun RoseNote(message:String){
    Surface(Modifier.fillMaxWidth(),shape=MaterialTheme.shapes.large,color=blush){
        Text(message,Modifier.padding(horizontal=14.dp,vertical=12.dp),style=MaterialTheme.typography.bodySmall)
    }
}
