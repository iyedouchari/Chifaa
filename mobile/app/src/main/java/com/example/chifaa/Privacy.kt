package com.example.chifaa

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.*
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalContext
import com.example.chifaa.data.*
import org.json.*

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal fun exportText(data: JSONObject,format:String):String {
    if(format=="JSON")return data.toString(2)
    return "section,json\r\n"+data.keys().asSequence().joinToString("\r\n") { key->
        val value=JSONArray().put(data.get(key)).toString().drop(1).dropLast(1).replace("\"","\"\"")
        "$key,\"$value\""
    }
}

@Composable
internal fun Privacy(api:ChifaaApi,token:String,run:Runner,busy:Boolean,version:String,text:(String)->String,changed:(String,Boolean)->Unit,onNavigate:()->Unit){
    val context=LocalContext.current
    var records by remember { mutableStateOf(emptyList<JSONObject>()) }
    var selected by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf(false) }
    var receipt by remember { mutableStateOf("") }
    var format by remember { mutableStateOf("JSON") }
    var file by remember { mutableStateOf("") }
    var saved by remember { mutableStateOf(false) }
    val picker=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")){uri->
        val payload=file
        file=""
        if(uri!=null)run {
            withContext(Dispatchers.IO){requireNotNull(context.contentResolver.openOutputStream(uri)).bufferedWriter().use { it.write(payload) }}
            saved=true
        }
    }
    fun load()=run {records=api.consents(token).getJSONArray("consents").rows()}
    LaunchedEffect(Unit){load()}
    val purposes=mapOf("Service use" to R.string.service_consent,"Health data" to R.string.health_consent,"Survey" to R.string.survey_consent)
    val record=records.firstOrNull { it.optString("consent_purpose")==selected }
    val given=records.any { it.optString("consent_purpose")==selected&&it.optString("consent_status")=="Given"&&it.optString("consent_version")==version }
    val action=when(selected){"delete"->R.string.delete_account;else->if(given)R.string.withdraw else R.string.restore}
    LaunchedEffect(selected){onNavigate()}
    if(selected.isEmpty()){
        Text(stringResource(R.string.consents_title),style=MaterialTheme.typography.titleLarge)
        if(records.isEmpty()&&!busy)TextButton(onClick={load()}){Text(stringResource(R.string.retry))}
        purposes.forEach { (purpose,title)->
            val latest=records.firstOrNull { it.optString("consent_purpose")==purpose }
            val active=latest?.optString("consent_status")=="Given" && latest.optString("consent_version")==version
            Surface(onClick={selected=purpose},enabled=!busy&&records.isNotEmpty(),modifier=Modifier.fillMaxWidth(),shape=panelShape,shadowElevation=3.dp){
                Row(Modifier.padding(15.dp),horizontalArrangement=Arrangement.spacedBy(12.dp)){
                    TileIcon(when(title){
                        R.string.service_consent -> R.drawable.ic_privacy
                        R.string.health_consent -> R.drawable.ic_heart
                        else -> R.drawable.ic_chat
                    })
                    Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(7.dp)){
                        Text(stringResource(title),style=MaterialTheme.typography.titleMedium,fontWeight=androidx.compose.ui.text.font.FontWeight.Bold)
                        if(latest!=null){
                            val stamp=latest.optString("decided_at").take(10)
                            Text(stringResource(if(active) R.string.status_given else R.string.status_declined)+" · "+shortDate(stamp),
                                style=MaterialTheme.typography.bodySmall)
                        }
                        OutlinedButton(enabled=!busy&&records.isNotEmpty(),onClick={selected=purpose},shape=MaterialTheme.shapes.medium,modifier=Modifier.fillMaxWidth()){
                            Text(stringResource(if(active)R.string.withdraw else R.string.restore))
                        }
                    }
                }
            }
        }
        Button(enabled=!busy,onClick={selected="export"},modifier=Modifier.fillMaxWidth(),shape=MaterialTheme.shapes.medium){Text(stringResource(R.string.export_data))}
        OutlinedButton(enabled=!busy&&receipt.isEmpty(),onClick={selected="delete"},modifier=Modifier.fillMaxWidth(),shape=MaterialTheme.shapes.medium){Text(stringResource(R.string.delete_account))}
        if(receipt.isNotEmpty())Text(stringResource(R.string.request_sent)+" · "+receipt)
        return
    }
    androidx.activity.compose.BackHandler {if(!busy)selected=""}
    if(selected=="export"){
        Choice(stringResource(R.string.export_format),listOf("JSON","CSV"),listOf("JSON","CSV"),format){format=it;saved=false}
        Button(enabled=!busy,onClick={
            run {
                val response=api.request("/me/export",token=token)
                file=exportText(response,format)
                picker.launch("chifaa."+format.lowercase())
            }
        }){Text(stringResource(R.string.export_data))}
        if(saved)Text(stringResource(R.string.export_done))
        return
    }
    if(selected!="delete"){
        Text(stringResource(purposes.getValue(selected)),style=MaterialTheme.typography.titleLarge)
        Text(text(selected))
        Text(stringResource(when(record?.optString("consent_status")){
            "Given"->if(given) R.string.status_given else R.string.status_expired
            "Withdrawn"->R.string.status_withdrawn
            "Declined"->R.string.status_declined
            else->R.string.status_expired
        }))
        record?.let {
            val date=it.optString("withdrawn_at").takeUnless { d->d=="null"||d.isEmpty() } ?: it.optString("decided_at")
            if(date.length>=10) Text(date.take(10).split("-").reversed().joinToString("/"))
        }
        if(given&&selected=="Service use")Text(stringResource(R.string.warning_service))
        if(given&&selected=="Health data")Text(stringResource(R.string.warning_health))
    }
    Button(enabled=!busy,onClick={confirm=true}){Text(stringResource(action))}
    if(confirm)AlertDialog(onDismissRequest={confirm=false},title={Text(stringResource(action)+" ?")},
        dismissButton={TextButton(onClick={confirm=false}){Text(stringResource(R.string.cancel))}},
        confirmButton={Button(onClick={
            confirm=false
            val purpose=selected
            run {
                if(purpose=="delete"){
                    receipt=api.request("/me/deletion","POST",JSONObject().put("record_type","Deletion request"),token).getString("request_id")
                }else{
                    val response=api.request("/consents/"+purpose.replace(" ","%20"),"PUT",JSONObject().put("given",!given).put("version",version),token)
                    records=response.getJSONArray("consents").rows()
                    changed(purpose,!given)
                }
                selected=""
            }
        }){Text(stringResource(R.string.confirm))}})
}
