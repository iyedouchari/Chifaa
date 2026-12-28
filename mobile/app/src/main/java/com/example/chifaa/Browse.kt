package com.example.chifaa

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.graphics.Color
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.*
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalContext
import com.example.chifaa.data.*
import org.json.*

import android.content.Intent
import android.net.Uri
import kotlinx.coroutines.launch

private val types=listOf("Oncology","Psychological","Legal","Fertility","Financial","Peers","Prosthetics and wigs","Transport","CNAM support")
private fun translate(code:String,codes:List<String>,labels:Array<String>)=labels.getOrNull(codes.indexOf(code))?:code

@Composable
internal fun Browse(vm:PatientViewModel, token:String, library:Boolean, run:Runner, busy:Boolean, initialQuery:String="") {
    val path=if(library) "/library" else "/directory"
    val listing by remember(path){vm.listing(path)}.collectAsState()
    var selected by remember(path,initialQuery) { mutableStateOf<JSONObject?>(null) }
    var query by remember(path,initialQuery) { mutableStateOf(initialQuery) }
    var filter by remember { mutableStateOf("") }
    var second by remember { mutableStateOf("") }
    val scope=rememberCoroutineScope()
    val govNames=stringArrayResource(R.array.governorate_labels)
    val langNames=stringArrayResource(R.array.language_labels)
    val typeNames=stringArrayResource(R.array.public_categories)
    val all=stringResource(R.string.all_items)
    fun refresh()=run { vm.load(path,token) }
    val connectivity=LocalContext.current.getSystemService(android.net.ConnectivityManager::class.java)
    var reconnect by remember { mutableIntStateOf(0) }
    DisposableEffect(connectivity) {
        val callback=object:android.net.ConnectivityManager.NetworkCallback(){
            private var disconnected=connectivity?.activeNetwork==null
            override fun onLost(network:android.net.Network){ disconnected=true }
            override fun onAvailable(network:android.net.Network){
                if(disconnected) scope.launch { reconnect++ }
                disconnected=false
            }
        }
        connectivity?.registerDefaultNetworkCallback(callback)
        onDispose { connectivity?.unregisterNetworkCallback(callback) }
    }
    LaunchedEffect(path,reconnect){refresh()}
    val items=if(library)published(listing.items) else listing.items
    var opened by remember(initialQuery) { mutableStateOf(false) }
    LaunchedEffect(initialQuery,items){
        if(!opened && initialQuery.isNotBlank()){
            items.firstOrNull { it.optString("content_id")==initialQuery }?.let {
                opened=true
                query=""
                selected=it
                runCatching { vm.repository.viewed(it) }
            }
        }
    }
    val key=if(library)"content_id" else "org_id"
    val item=selected?.let { previous->items.firstOrNull { it.optString(key)==previous.optString(key) } }
    if(item!=null){
        androidx.activity.compose.BackHandler { selected=null }
        TextButton(onClick={selected=null}){Text(stringResource(R.string.all_items))}
        if(library){
            if(item.optBoolean("is_fictional")) Text(stringResource(R.string.fiction))
            Text(item.getString("title"),style=MaterialTheme.typography.headlineSmall)
            Text(item.getString("topic")+" · "+translate(item.getString("language"),languages,langNames))
            Text(item.getString("content_text"))
            HorizontalDivider()
            Text(stringResource(R.string.source)+" · "+item.optString("source_type")+" · "+item.getString("source_reference"))
            Text(stringResource(R.string.evidence)+" · "+translate(item.optString("evidence_level"),listOf("High","Moderate","Low","Expert opinion"),stringArrayResource(R.array.proof)))
            Text(stringResource(R.string.review)+" · "+item.getString("review_date"))
        }else{
            Text(item.getString("org_name"),style=MaterialTheme.typography.headlineSmall)
            Text(translate(item.getString("service_type"),types,typeNames)+" · "+translate(item.getString("governorate"),governorates,govNames))
            val contact=item.optString("address","—")
            Text(stringResource(R.string.address)+" · "+contact.substringBefore("\nhttps://"))
            val site=contact.substringAfter("\nhttps://","")
            if(site.isNotEmpty()){
                val handler=androidx.compose.ui.platform.LocalUriHandler.current
                val web="https://"+site
                TextButton({runCatching { handler.openUri(web) }}){
                    Text(stringResource(R.string.source)+" · "+Uri.parse(web).host)
                }
            }
            val langs=item.getJSONArray("languages")
            Text(List(langs.length()){translate(langs.getString(it),languages,langNames)}.joinToString())
            Text(stringResource(R.string.cost)+" · "+translate(item.optString("cost"),listOf("Free","Covered by CNAM","Paid","Unknown"),stringArrayResource(R.array.prices)))
            Text(stringResource(R.string.checked)+" · "+shortDate(item.getString("verified_date")))
            val number=item.optString("contact_phone","").replace(" ","")
            val context=LocalContext.current
            val dial=Intent(Intent.ACTION_DIAL,Uri.fromParts("tel",number,null))
            val enabled=item.optBoolean("phone_validated")&&Regex("[+]?[0-9]{8,15}").matches(number)
            var unavailable by remember { mutableStateOf(false) }
            if(number.isNotBlank() && number!="00000000")Text(number)
            Button(enabled=enabled,onClick={runCatching { context.startActivity(dial) }.onFailure { unavailable=true }}){Text(stringResource(R.string.dial))}
            if(!enabled||unavailable) Text(stringResource(R.string.no_call))
        }
        return
    }
    val arabic=androidx.compose.ui.platform.LocalLayoutDirection.current==androidx.compose.ui.unit.LayoutDirection.Rtl
    val primary=MaterialTheme.colorScheme.primary
    val topics=if(library)items.map{it.getString("topic")}.distinct().sortedBy { topic ->
        listOf("Fatigue","Nutrition","Fertilité").indexOf(topic).let { if(it<0)99 else it }
    } else types
    val labels=if(library)topics else typeNames.toList()
    val localeLabels=if(library)listOf(langNames[1],langNames[2]) else govNames.toList()
    val codes=if(library)listOf("French","MSA") else governorates
    OutlinedTextField(query,{query=it},singleLine=true,
        shape=MaterialTheme.shapes.large,modifier=Modifier.fillMaxWidth(),
        colors=OutlinedTextFieldDefaults.colors(unfocusedContainerColor=Color.White,focusedContainerColor=Color.White,
            unfocusedBorderColor=MaterialTheme.colorScheme.secondaryContainer),
        placeholder={Text(if(arabic) "بحث" else if(library)"Rechercher une fiche…" else "Nom, ville ou service…")},
        trailingIcon={if(query.isNotBlank())TextButton({query=""}){Text("×",style=MaterialTheme.typography.titleLarge)}})
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(7.dp)){
        (listOf("")+topics).forEachIndexed { index,code ->
            val active=filter==code
            Surface(onClick={filter=if(active)"" else code},shape=pill,
                color=if(active) primary else blush,contentColor=if(active)Color.White else primary){
                Text(if(index==0)all else labels[index-1],Modifier.padding(horizontal=15.dp,vertical=10.dp),
                    style=MaterialTheme.typography.labelLarge)
            }
        }
    }
    Choice(stringResource(if(library)R.string.language else R.string.governorate),
        listOf("")+codes,listOf(all)+localeLabels,second){second=it}
    TextButton(enabled=!busy,onClick={refresh()}){Text(stringResource(R.string.reload))}
    if(listing.offline)Text(stringResource(R.string.offline_info))
    val words = remember(query) { searchWords(query) }
    val matches=items.filter { r ->
        val category=r.getString(if(library)"topic" else "service_type")
        val region=r.getString(if(library)"language" else "governorate")
        if (filter.isNotBlank() && category != filter) return@filter false
        if (second.isNotBlank() && region != second) return@filter false
        words.isEmpty() || matchesSearch(r, library, words,
            if (library) category else translate(category, types, typeNames),
            localeLabels.getOrNull(codes.indexOf(region)) ?: region)
    }
    if(library && matches.any { it.optBoolean("is_fictional") }) RoseNote(stringResource(R.string.fiction))
    if(matches.isEmpty()&&!busy) {
        Text(stringResource(R.string.empty))
        if(query.isNotBlank()||filter.isNotBlank()||second.isNotBlank())TextButton({query="";filter="";second=""}){Text(if(arabic)"مسح الفلاتر" else "Effacer les filtres")}
    }
    matches.forEach { r ->
        val metadata=if(library) listOf(r.getString("topic"),translate(r.getString("language"),languages,langNames),
            (if(arabic)"مراجعة " else "Revue le ")+shortDate(r.optString("review_date")))
            else listOf(translate(r.getString("service_type"),types,typeNames),
                translate(r.getString("governorate"),governorates,govNames),
                translate(r.optString("cost"),listOf("Free","Covered by CNAM","Paid","Unknown"),stringArrayResource(R.array.prices)))
        Card(onClick={
            selected=r
            if(library)scope.launch { runCatching { vm.repository.viewed(r) } }
        },modifier=Modifier.fillMaxWidth(),shape=panelShape,elevation=CardDefaults.cardElevation(3.dp),
            colors=CardDefaults.cardColors(containerColor=Color.White)){
            Row(Modifier.padding(14.dp),horizontalArrangement=Arrangement.spacedBy(12.dp),verticalAlignment=Alignment.CenterVertically){
                TileIcon(if(library)R.drawable.ic_library else R.drawable.ic_directory)
                Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(5.dp)){
                    Text(r.getString(if(library)"title" else "org_name"),style=MaterialTheme.typography.titleMedium,fontWeight=FontWeight.Bold)
                    Text(metadata.joinToString(" · "),style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
                    if(!library){
                        Text(r.optString("address").substringBefore("\nhttps://"),style=MaterialTheme.typography.bodyMedium)
                        Text(stringResource(R.string.checked)+" "+shortDate(r.optString("verified_date")),style=MaterialTheme.typography.labelMedium,color=primary)
                    }
                }
            }
        }
    }
}

internal fun matchesSearch(item: JSONObject, library: Boolean, words: List<String>,
                           category: String, locationOrLanguage: String): Boolean {
    val fields = if (library) {
        listOf(item.optString("title"), category, locationOrLanguage)
    } else {
        listOf(item.optString("org_name"), category, locationOrLanguage,
            item.optString("address").substringBefore("\nhttps://"), item.optString("contact_phone"))
    }
    val candidates = searchWords(fields.joinToString(" "))
    return words.all { word -> candidates.any { it.startsWith(word) } }
}

internal fun searchWords(value:String)=java.text.Normalizer.normalize(value,java.text.Normalizer.Form.NFD)
    .replace(Regex("\\p{M}+"),"").lowercase().replace(Regex("[^\\p{L}\\p{N}]+")," ").trim()
    .split(" ").filter { it.isNotEmpty() }

internal fun shortDate(value:String)=value.take(10).split("-").reversed().joinToString("/")
