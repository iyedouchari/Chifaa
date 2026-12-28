package com.example.chifaa.ui.patient.auth
import com.example.chifaa.*
import com.example.chifaa.R
import com.example.chifaa.data.Session

import android.os.Bundle
import androidx.compose.foundation.BorderStroke
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.sp
import androidx.compose.ui.Alignment
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import android.content.res.Configuration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import java.util.Locale
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.chifaa.data.ApiFailure
import com.example.chifaa.data.ChifaaApi
import com.example.chifaa.ui.theme.CHIFAATheme
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

private enum class Screen { AGE, MINOR, PHONE, OTP, CHECK_ACCOUNT, SERVICE, REGISTER_PROFILE, RENEW_SERVICE, HOME, SPACE, FERTILITY, EDIT_PROFILE }

private fun String.asciiDigits() = map { it.digitToIntOrNull()?.digitToChar() ?: it }.joinToString("")

private val ageBands = listOf("18–29", "30–39", "40–49", "50–59", "60+")
private fun JSONArray.objects(): List<JSONObject> = (0 until length()).map { getJSONObject(it) }
private fun JSONObject.savedName() = if (isNull("display_name")) "" else optString("display_name").trim()

private fun profileJson(age: String, governorate: String, language: String) =
    JSONObject().put("age_band", age).put("governorate", governorate).put("preferred_language", language)

@Composable
internal fun PatientGraph(registering:Boolean,restored:String?,save:(Session)->Unit,exit:()->Unit,logoutRemote:(String)->Unit) {
    val vm: com.example.chifaa.data.PatientViewModel = androidx.lifecycle.viewmodel.compose.viewModel()
    val api = vm.repository.api
    val scope = rememberCoroutineScope()
    val emptyProfile = remember { JSONObject() }
    var tab by remember { mutableStateOf("home") }
    var targetRoute by remember { mutableStateOf("") }
    var screen by remember { mutableStateOf(if(restored!=null) Screen.CHECK_ACCOUNT else if(registering) Screen.AGE else Screen.PHONE) }
    var adult by remember { mutableStateOf(registering) }
    var phone by remember { mutableStateOf("") }
    var code by remember { mutableStateOf("") }
    var challenge by remember { mutableStateOf("") }
    var ticket by remember { mutableStateOf("") }
    var token by remember { mutableStateOf("") }
    var version by remember { mutableStateOf("") }
    var consentTexts by remember { mutableStateOf<List<JSONObject>>(emptyList()) }
    var health by remember { mutableStateOf(false) }
    var serviceAccepted by remember { mutableStateOf(false) }
    var survey by remember { mutableStateOf(false) }
    var profile by remember { mutableStateOf(JSONObject()) }
    var busy by remember { mutableStateOf(false) }
    var pending by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    var error by remember { mutableStateOf<Int?>(null) }

    var space by remember { mutableStateOf<JSONObject?>(null) }

    fun runApi(work: suspend () -> Unit) {
        if (busy) return
        busy = true
        error = null
        pending = scope.launch {
            try { work() } catch (e: CancellationException) { throw e }
            catch (e: ApiFailure) {
                if(e.code=="TICKET_INVALID" || e.code=="ACCOUNT_ALREADY_EXISTS"){
                    ticket="";code="";screen=Screen.PHONE
                }
                if(e.code=="SERVICE_CONSENT_REQUIRED" && token.isNotEmpty()){
                    space=null;profile=JSONObject();health=false
                    screen=Screen.RENEW_SERVICE
                }
                if (e.code in listOf("AUTH_REQUIRED","ACCOUNT_UNAVAILABLE")) {
                    token = ""; ticket = ""; phone = ""; code = ""; profile = JSONObject()
                    exit();return@launch
                }
                if (e.code == "HEALTH_CONSENT_REQUIRED") {
                    health = false; space = null; screen = Screen.HOME
                }
                error = when (e.code) {
                    "NOT_FOUND" -> R.string.auth_missing
                    "OTP_INVALID" -> R.string.error_code
                    "OTP_COOLDOWN" -> R.string.error_cooldown
                    "INVALID_REQUEST" -> R.string.error_input
                    "ACCOUNT_UNAVAILABLE", "AUTH_REQUIRED" -> R.string.error_session
                    "HEALTH_CONSENT_REQUIRED" -> R.string.health_consent
                    "SERVICE_CONSENT_REQUIRED" -> R.string.error_consent
                    "ACCOUNT_ALREADY_EXISTS" -> R.string.already_registered
                    "TICKET_INVALID" -> R.string.error_session
                    else -> R.string.error_general
                }
            } catch (_: Exception) { error = R.string.error_connection }
            finally { busy = false }
        }
    }

    suspend fun loadTexts() {
        val result = api.consentTexts()
        version = result.getString("version")
        consentTexts = result.getJSONArray("texts").objects()
    }
    val localeCode = when (profile.optString("preferred_language")) {
        "MSA", "Darija" -> "ar"
        "French" -> "fr"
        else -> LocalConfiguration.current.locales[0].language
    }
    fun textFor(purpose: String): String =
        consentTexts.firstOrNull { it.optString("purpose") == purpose }?.optString(if (localeCode=="ar") "ar" else "fr").orEmpty()

    fun reset() {
        tab="home";targetRoute=""
        pending?.cancel()
        if(token.isNotEmpty())logoutRemote(token)
        phone = ""; code = ""; challenge = ""; ticket = ""; token = ""
        space = null; profile = JSONObject(); health = false; survey = false; error = null
        consentTexts = emptyList(); version = ""; exit()
    }

    suspend fun resumeAccount() {
        loadTexts()
        val decisions = api.consents(token).getJSONArray("consents").objects()
        fun granted(purpose: String) = decisions.any {
            it.optString("consent_purpose") == purpose &&
                it.optString("consent_status") == "Given" && it.optString("consent_version") == version
        }
        health = granted("Health data")
        val target = if (granted("Service use")) {
            profile = api.profile(token)
            Screen.HOME
        } else Screen.RENEW_SERVICE
        if (token != restored) save(Session("patient",token))
        // Publish the loaded account and the enabled navigation together.
        androidx.compose.runtime.snapshots.Snapshot.withMutableSnapshot {
            busy = false
            screen = target
        }
    }
    LaunchedEffect(restored){
        if(restored!=null)runApi { token=restored;resumeAccount() }
    }
    if(screen==Screen.CHECK_ACCOUNT){
        Column(Modifier.safeDrawingPadding().padding(24.dp)){
            if(error!=null){
                Text(androidx.compose.ui.res.stringResource(R.string.session_check_error))
                Button({runApi{resumeAccount()}}){ Text(stringResource(R.string.retry)) }
                TextButton({reset()}){ Text(androidx.compose.ui.res.stringResource(R.string.back_home_screen)) }
            }else CircularProgressIndicator()
        }
        androidx.activity.compose.BackHandler { if(!busy)reset() }
        return
    }
    val scroll=rememberScrollState()
    LaunchedEffect(screen){ scroll.scrollTo(0) }
    LaunchedEffect(error){ if(error!=null)scroll.scrollTo(0) }
    androidx.activity.compose.BackHandler(enabled=screen!=Screen.HOME && screen!=Screen.SPACE){
        if(!busy) error=null
        if(!busy) when(screen){
            Screen.FERTILITY->{error=null;screen=Screen.SPACE}
            Screen.EDIT_PROFILE->screen=Screen.HOME
            Screen.OTP->{error=null;screen=Screen.PHONE}
            Screen.SERVICE->screen=Screen.AGE
            Screen.PHONE->if(registering)screen=Screen.SERVICE else reset()
            Screen.REGISTER_PROFILE->{ticket="";screen=Screen.PHONE}
            else->reset()
        }
    }
    val patientContext = LocalContext.current
    val systemConfig = LocalConfiguration.current
    val configuration = remember(systemConfig,localeCode) {
        Configuration(systemConfig).apply { setLocale(Locale.forLanguageTag(localeCode)) }
    }
    val localized = remember(patientContext,configuration) { patientContext.createConfigurationContext(configuration) }
    CompositionLocalProvider(
        LocalContext provides localized,
        LocalConfiguration provides configuration,
        LocalLayoutDirection provides if (localeCode == "ar") LayoutDirection.Rtl else LayoutDirection.Ltr
    ) {
    fun healthPage() {
        if (health && screen != Screen.SPACE) runApi {
            space=api.healthSpace(token)
            screen=Screen.SPACE
        }
    }
    val isProfile = screen == Screen.HOME && tab == "profile"
    Scaffold(containerColor = if (screen == Screen.HOME && tab in listOf("home","profile")) Color(0xFFFFF7FA) else MaterialTheme.colorScheme.background, bottomBar={
        if ((screen==Screen.HOME && !isProfile) || screen==Screen.SPACE || screen==Screen.FERTILITY) {
            PatientTabs(if(screen==Screen.SPACE)"health" else if(screen==Screen.FERTILITY)"library" else tab,health,busy) { route ->
                if(route=="health")healthPage()
                else {
                    space=null
                    screen=Screen.HOME
                    targetRoute=route
                }
            }
        }
    }) { padding ->
        BoxWithConstraints(Modifier.fillMaxSize().padding(padding)) {
        val profileHeight = maxHeight - 92.dp
        Column(
            modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp)
                .verticalScroll(scroll).padding(vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            if(screen !in listOf(Screen.HOME,Screen.SPACE,Screen.FERTILITY)) Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
                Icon(painterResource(R.drawable.ic_brand),null,Modifier.size(34.dp),tint=MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(10.dp))
                Text(stringResource(R.string.app_name), style = MaterialTheme.typography.titleLarge,
                    fontWeight=FontWeight.Bold,color = MaterialTheme.colorScheme.primary,modifier=Modifier.weight(1f))
            }
            if(screen==Screen.AGE) Surface(shape=MaterialTheme.shapes.large,color=MaterialTheme.colorScheme.primaryContainer) {
                Text(stringResource(R.string.care_notice),Modifier.fillMaxWidth().padding(16.dp),style=MaterialTheme.typography.bodyMedium)
            }
            error?.let { Text(stringResource(it), color = MaterialTheme.colorScheme.error) }
            if(busy)LinearProgressIndicator(Modifier.fillMaxWidth())
            when (screen) {
                Screen.CHECK_ACCOUNT -> Unit
                Screen.AGE -> {
                    Text(stringResource(R.string.welcome),style=MaterialTheme.typography.headlineMedium)
                    Text(stringResource(R.string.age_title), style = MaterialTheme.typography.headlineSmall)
                    Text(stringResource(R.string.age_message))
                    Button(enabled=!busy,onClick = { runApi { loadTexts();screen=Screen.SERVICE } }, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.age_yes)) }
                    OutlinedButton(enabled=!busy,onClick = { screen = Screen.MINOR }, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.age_no)) }
                }
                Screen.MINOR -> {
                    Text(stringResource(R.string.minor_title), style = MaterialTheme.typography.headlineSmall)
                    Text(stringResource(R.string.minor_message))
                    OutlinedButton(onClick = { reset() }) { Text(stringResource(R.string.back)) }
                }
                Screen.PHONE -> {
                    Text(if(registering)androidx.compose.ui.res.stringResource(R.string.create_patient) else androidx.compose.ui.res.stringResource(R.string.sign_in_patient), style = MaterialTheme.typography.headlineSmall)
                    OutlinedTextField(value = phone, onValueChange = { phone = it.take(40).asciiDigits() }, label = { Text(stringResource(R.string.phone)) },
                        modifier = Modifier.fillMaxWidth(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), singleLine = true)
                    if(!registering) Row(verticalAlignment=Alignment.CenterVertically){
                        Checkbox(adult,{adult=it},enabled=!busy)
                        Text(androidx.compose.ui.res.stringResource(R.string.age_confirmation))
                    }
                    Button(enabled = !busy && adult && phone.isNotBlank(), onClick = {
                        runApi { challenge = api.requestOtp(phone).getString("challenge_id"); code = ""; screen = Screen.OTP }
                    }, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.send_code)) }
                    OutlinedButton(onClick = { error=null;if(registering)screen=Screen.SERVICE else reset() }, enabled = !busy) { Text(stringResource(R.string.back)) }
                }
                Screen.OTP -> {
                    Text(stringResource(R.string.verify_title), style = MaterialTheme.typography.headlineSmall)
                    Text(stringResource(R.string.verification_code_help))
                    OutlinedTextField(value = code, onValueChange = { code = it.asciiDigits().filter(Char::isDigit).take(6) },
                        label = { Text(stringResource(R.string.code)) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true, modifier = Modifier.fillMaxWidth())
                    Button(enabled = !busy && code.length == 6, modifier = Modifier.fillMaxWidth(), onClick = {
                        runApi {
                            val result = api.verifyOtp(challenge, code)
                            val existing=result.getString("status")=="authenticated"
                            if (existing == registering) {
                                if(existing)logoutRemote(result.getString("access_token"))
                                code="";screen=Screen.PHONE
                                error=if(registering) R.string.already_registered else R.string.no_account
                            } else if (!registering) {
                                token = result.getString("access_token")
                                code = ""; phone = ""
                                screen=Screen.CHECK_ACCOUNT
                                resumeAccount()
                            } else {
                                ticket = result.getString("registration_ticket")
                                code = ""; screen = Screen.REGISTER_PROFILE
                            }
                        }
                    }) { Text(stringResource(R.string.verify)) }
                    OutlinedButton(enabled = !busy, onClick = { error=null;code="";screen=Screen.PHONE }) { Text(stringResource(R.string.back)) }
                }
                Screen.SERVICE, Screen.RENEW_SERVICE -> {
                    val renewal=screen==Screen.RENEW_SERVICE
                    ConsentPanel(renewal,busy,serviceAccepted,health,survey,::textFor,
                        onService={serviceAccepted=it},onHealth={health=it},onSurvey={survey=it},
                        onContinue={all->
                            if(renewal)runApi{
                                api.grantService(token,version);screen=Screen.CHECK_ACCOUNT;resumeAccount()
                            }else if(all||serviceAccepted){
                                serviceAccepted=true
                                if(all){health=true;survey=true}
                                screen=Screen.PHONE
                            }
                        },onRefuse=::reset)
                }
                Screen.REGISTER_PROFILE, Screen.EDIT_PROFILE -> {
                    val editing = screen == Screen.EDIT_PROFILE
                    ProfileForm(profile = if (editing) profile else emptyProfile, busy = busy, onSubmit = { data ->
                        runApi {
                            if (editing) profile = api.updateProfile(token, data)
                            else {
                                val result = api.register(ticket, version, health, survey, data)
                                token = result.getString("access_token")
                                ticket = ""
                                profile = api.profile(token)
                                save(Session("patient",token))
                            }
                            screen = Screen.HOME
                        }
                    })
                    OutlinedButton(enabled = !busy, onClick = { if (editing) screen = Screen.HOME else reset() }) { Text(stringResource(R.string.cancel)) }
                }
                Screen.FERTILITY -> {
                    OutlinedButton(enabled=!busy,onClick={error=null;screen=Screen.SPACE}) { Text(stringResource(R.string.space)) }
                    if(health)Browse(vm,token,true,::runApi,busy,stringResource(R.string.fertility_search))
                }
                Screen.SPACE -> {
                    fun leave() { space = null; error = null; screen = Screen.HOME }
                    androidx.activity.compose.BackHandler { if (!busy) leave() }
                    TextButton(enabled = !busy, onClick = { leave() }) { Text("←  "); Text(stringResource(R.string.back)) }
                    if(health)space?.let { snapshot ->
                        HealthSpace(snapshot, busy,openArticles={screen=Screen.FERTILITY}) { path, body ->
                            runApi { space = api.healthSpace(token, path, body) }
                        }
                    }
                }
                Screen.HOME -> {
                    fun logout() {
                        reset()
                    }
                    Portal(vm,token,health,busy,::runApi,requested=targetRoute,onRoute={tab=it},consume={targetRoute=""},
                        changeLanguage={
                            val next=if(localeCode=="ar") "French" else "MSA"
                            runApi { profile=api.updateProfile(token,profileJson(profile.getString("age_band"),profile.getString("governorate"),next)) }
                        },displayName=profile.savedName(),onNavigate={error=null;scope.launch { scroll.scrollTo(0) }},openHealth={
                        runApi { space=api.healthSpace(token);screen=Screen.SPACE }
                    },profile={
                        val region = stringArrayResource(R.array.governorate_labels).getOrNull(governorates.indexOf(profile.optString("governorate")))
                        val language = stringArrayResource(R.array.language_labels).getOrNull(languages.indexOf(profile.optString("preferred_language")))
                        val ar = LocalLayoutDirection.current == LayoutDirection.Rtl
                        val name = profile.savedName()
                        val accent = Color(0xFFC50049)
                        val muted = Color(0xFF785F6A)
                        val ink = Color(0xFF392630)
                        Column(Modifier.fillMaxWidth().heightIn(min=profileHeight.coerceAtLeast(0.dp)),
                            horizontalAlignment=Alignment.CenterHorizontally, verticalArrangement=Arrangement.spacedBy(12.dp)) {
                            PatientAvatar(name)
                            Text(stringResource(R.string.profile_title), color=ink, fontSize=25.sp, fontWeight=FontWeight.Bold)
                            Surface(Modifier.fillMaxWidth(), shape=panelShape, color=Color.White, shadowElevation=3.dp) {
                                Column(Modifier.padding(16.dp), verticalArrangement=Arrangement.spacedBy(8.dp)) {
                                    Text(stringResource(R.string.display_name), color=muted, style=MaterialTheme.typography.bodySmall)
                                    Text(name.ifBlank { "—" }, color=ink, fontWeight=FontWeight.SemiBold)
                                }
                            }
                            val details = listOf(stringResource(R.string.age_band) to profile.optString("age_band"),
                                stringResource(R.string.governorate) to region,
                                (if(ar) "لغة المحادثة" else "Langue de conversation") to language)
                            details.forEach { (label,value) ->
                                Surface(Modifier.fillMaxWidth(), shape=panelShape, color=Color.White, shadowElevation=3.dp) {
                                    Row(Modifier.padding(horizontal=16.dp, vertical=12.dp), verticalAlignment=Alignment.CenterVertically) {
                                        Text(label, Modifier.weight(1f), color=muted)
                                        Text(value ?: "—", color=ink, fontWeight=FontWeight.SemiBold)
                                    }
                                }
                            }
                            Button(enabled=!busy, onClick={screen=Screen.EDIT_PROFILE}, modifier=Modifier.fillMaxWidth().heightIn(min=52.dp),
                                colors=ButtonDefaults.buttonColors(containerColor=blush, contentColor=accent)) {
                                Text(stringResource(R.string.edit_profile), fontWeight=FontWeight.Bold)
                            }
                            Spacer(Modifier.weight(1f))
                            OutlinedButton(enabled=!busy, onClick=::logout, modifier=Modifier.fillMaxWidth().heightIn(min=52.dp),
                                border=BorderStroke(1.5.dp,accent), colors=ButtonDefaults.outlinedButtonColors(containerColor=Color.White,contentColor=accent)) {
                                Text(stringResource(R.string.logout), fontWeight=FontWeight.Bold)
                            }
                        }
                    },version=version,consentText=::textFor,onConsent={purpose,given->
                        when(purpose){
                            "Health data" -> {health=given;space=null}
                            "Survey" -> survey=given
                            "Service use" -> if(!given)logout()
                        }
                    })
                }
            }

        }
    }
    }
    }
}

@Composable
private fun ProfileForm(profile: JSONObject, busy: Boolean, onSubmit: (JSONObject) -> Unit) {
    var age by remember(profile) { mutableStateOf(profile.optString("age_band", "")) }
    var governorate by remember(profile) { mutableStateOf(profile.optString("governorate", "")) }
    var language by remember(profile) { mutableStateOf(if (profile.optString("preferred_language") in listOf("MSA","Darija")) "MSA" else "French") }
    var name by remember(profile) { mutableStateOf(profile.savedName()) }
    OutlinedTextField(name, { if (it.length <= 64) name = it }, singleLine = true,
        enabled = !busy, label = { Text(stringResource(R.string.display_name)) }, modifier = Modifier.fillMaxWidth())
    Text(stringResource(R.string.profile_title), style = MaterialTheme.typography.headlineSmall)
    Choice(stringResource(R.string.age_band), ageBands, ageBands, age) { age = it }
    Choice(stringResource(R.string.governorate), governorates, stringArrayResource(R.array.governorate_labels).toList(), governorate) { governorate = it }
    val choices = listOf("French","MSA")
    val names = stringArrayResource(R.array.language_labels)
    Choice(stringResource(R.string.language), choices, choices.map { names[languages.indexOf(it)] }, language) { language = it }
    Button(onClick = { onSubmit(profileJson(age, governorate, language).put("display_name", name.trim())) }, enabled = !busy && age in ageBands && governorate in governorates && language in languages, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.save)) }
}

