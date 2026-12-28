package com.example.chifaa.ui.staff.home

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.unit.dp
import com.example.chifaa.*
import com.example.chifaa.data.*
import com.example.chifaa.ui.staff.knowledge.*
import com.example.chifaa.ui.staff.directory.*
import com.example.chifaa.ui.staff.safety.*
import com.example.chifaa.ui.staff.deletionrequests.*
import org.json.*

import androidx.activity.compose.BackHandler
import kotlinx.coroutines.*

@Composable
fun Workspace(api:ChifaaApi,session:Session,staff:String,area:String,leave:()->Unit,exit:()->Unit,scroll:androidx.compose.foundation.ScrollState){
    val scope=rememberCoroutineScope()
    val path="/staff/"+area
    val id=ids.getValue(area)
    val dict=dictionary()
    var reviewers by remember { mutableStateOf(listOf(staff)) }
    var rows by remember{mutableStateOf(emptyList<JSONObject>())}
    var selected by remember{mutableStateOf<JSONObject?>(null)}
    var action by remember{mutableStateOf("")}
    var query by remember{mutableStateOf("")}
    var filter by remember{mutableStateOf("")}
    var busy by remember{mutableStateOf(false)}
    var message by remember{mutableStateOf("")}
    var consents by remember{mutableStateOf<List<JSONObject>?>(null)}
    LaunchedEffect(selected,action,message){scroll.scrollTo(0)}
    val row=selected
    fun back(){
        if(busy)return
        message=""
        when{
            action.isNotEmpty()->action=""
            row!=null->{selected=null;consents=null}
            else->leave()
        }
    }
    fun run(block:suspend ()->Unit){
        if(busy)return
        busy=true;message=""
        scope.launch{
            try{block()}
            catch(e:CancellationException){throw e}
            catch(e:ApiFailure){
                when(e.code){
                    "AUTH_REQUIRED","STAFF_AUTH_REQUIRED","STAFF_REQUIRED"->exit()
                    "FORBIDDEN"->message="Cette opération ne vous est pas autorisée."
                    "INVALID_STATE","CONFLICT"->message="État incompatible. Actualisez la liste."
                    else->message="Vérifiez les champs, la révision et les dates."
                }
            }catch(e:Exception){message="Connexion impossible. Actualisez la liste."}
            finally{busy=false}
        }
    }
    suspend fun load(){
        if (area=="safety") {
            reviewers=api.request("$path/reviewers",token=session.token).getJSONArray("items").rows()
                .map { it.getString("staff_id") }
        }
        rows=api.request(path,token=session.token).getJSONArray("items").rows()
    }
    LaunchedEffect(area){run{load()}}
    BackHandler{back()}
    TextButton({back()},enabled=!busy){Text("Retour")}
    TeamHeader(titles.getValue(area), roles.getValue(session.area), teamColor(session.area))
    if(busy)LinearProgressIndicator(Modifier.fillMaxWidth())
    if(message.isNotBlank()) {
        if(message=="Modification enregistrée.") StatusLabel(message)
        else Text(message,color=MaterialTheme.colorScheme.error)
    }
    fun title(r:JSONObject)=when(area){
        "reviews" -> r.value("title")+" · "+r.value("content_version").removePrefix("v")
        "knowledge"->r.value("title")+" · "+r.value("content_version").removePrefix("v")+" · "+if(r.value("queue")=="review")"À relire" else dict[r.value("approval_status")]
        "directory"->r.value("org_name")+" · "+dict[r.value("governorate")]
        "safety"->dict[r.value("severity")]+" · "+dict[r.value("event_status")]+" · "+r.value("flagged_at").take(16).replace('T',' ')
        else->r.value(id)+" · "+if(r.isNull("closed_at"))"En attente" else "Clôturée"
    }
    if(action!=""){
        Text(row?.let{title(it)}?:"")
        Editor(area,action,row?:JSONObject(),staff,busy,reviewers){body->run{
            val suffix=if(row==null)"" else "/"+row.getString(id)
            api.request(path+suffix+"/"+action,"POST",body,session.token)
            selected=null;action="";consents=null;rows=emptyList();query="";filter=""
            load()
            message="Modification enregistrée."
        }}
    }else if(row==null){
        if(session.area=="content" && area in listOf("knowledge","directory"))Button({action="create"},enabled=!busy){Text(if(area=="knowledge")"Créer un brouillon" else "Ajouter un service")}
        val priority = when (area) {
            "knowledge" -> if(session.area=="clinical") "À relire" else "Brouillons à préparer"
            "reviews" -> "À évaluer"
            "directory" -> "À vérifier"
            "safety" -> "Sans référent"
            else -> "À traiter"
        }
        fun pending(item: JSONObject) = when(area) {
            "knowledge" -> if(session.area=="clinical") item.value("queue")=="review"
                else item.value("approval_status")=="Draft" && item.value("queue")!="review"
            "reviews" -> item.isNull("decision")
            "directory" -> item.optBoolean("overdue")
            "safety" -> item.isNull("reviewer_id") && item.value("event_status")!="Closed"
            else -> item.isNull("closed_at")
        }
        var priorityOnly by remember { mutableStateOf(false) }
        Row(Modifier.fillMaxWidth(), verticalAlignment=androidx.compose.ui.Alignment.CenterVertically,
            horizontalArrangement=Arrangement.SpaceBetween) {
            FilterChip(selected=priorityOnly,onClick={priorityOnly=!priorityOnly},
                label={Text("$priority · ${rows.count { pending(it) }}")})
            TextButton({run{load()}},enabled=!busy){Text("Actualiser")}
        }
        OutlinedTextField(query,{query=it},Modifier.fillMaxWidth(),label={Text("Rechercher")})
        val field=when(area){"knowledge"->"approval_status";"directory"->"service_type";"safety"->"severity";else->"closed_at"}
        fun category(r:JSONObject)=when {
            area=="reviews" -> r.value("decision").ifBlank { "Pending" }
            area=="deletions" -> if(r.isNull(field)) "En attente" else "Clôturée"
            area=="knowledge" && r.value("queue")=="review" -> "À relire"
            else -> r.value(field)
        }
        val options=listOf("")+rows.map{category(it)}.distinct()
        LaunchedEffect(options){if(filter !in options)filter=""}
        Choice("Filtrer",options,options.map{if(it=="")"Tous" else dict[it]?:it},filter){filter=it}
        val matching=rows.filter {
            (!priorityOnly || pending(it)) && (filter=="" || category(it)==filter) &&
                (title(it)+" "+category(it)+" "+it.keys().asSequence().map { k -> it.optString(k) }.joinToString(" ")).contains(query.trim(),true)
        }
        if(!busy && matching.isNotEmpty()) Text("${matching.size} résultat"+if(matching.size>1)"s" else "",style=MaterialTheme.typography.labelLarge)
        if(!busy&&matching.isEmpty()&&message.isEmpty())Text(if(rows.isEmpty()) "La file est vide." else "Aucun résultat")
        if (priorityOnly || filter.isNotBlank() || query.isNotBlank())
            TextButton({priorityOnly=false;filter="";query=""}) { Text("Effacer les filtres") }
        for(r in matching)OutlinedCard(onClick={selected=r;message=""},modifier=Modifier.fillMaxWidth(),enabled=!busy){
            Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(7.dp)){
                StatusLabel(dict[category(r)] ?: category(r),r.value("severity")=="Critical" || r.optBoolean("overdue"))
                Text(title(r),style=MaterialTheme.typography.titleMedium)
                when(area) {
                    "reviews" -> Text("${r.optInt("uses")} envois · ${r.optInt("rating_count")} avis")
                    "safety" -> Text(staffLabel(r.value("reviewer_id")).ifEmpty { "Sans référent" })
                    "deletions" -> Text("Reçue le "+shortDate(r.value("received_at")))
                }
                if(r.optBoolean("overdue"))Text("Vérification en retard · plus de 12 mois",color=MaterialTheme.colorScheme.error)
            }
        }
    }else{
        Text(title(row),style=MaterialTheme.typography.titleMedium)
        for((k,label) in labels)if(area!="reviews" && !row.isNull(k)){
            val value=if(k=="languages")row.getJSONArray(k).let { a->List(a.length()){dict[a.getString(it)]}.joinToString() }
                else if(k=="content_version")row.value(k).removePrefix("v")
                else if(k in listOf("clinical_reviewer","reviewer_id","handled_by"))staffLabel(row.value(k))
                else if(k=="trigger_type" && row.value(k).startsWith("Test ",ignoreCase=true)) "Exercice de signalement"
                else row.value(k).let{dict[it]?:it}
            DetailLine(label,value)
        }
        if(area=="knowledge"){
            if(session.area=="clinical"){
                val count = row.optInt("rating_count")
                Text(if(count==0) "Aucune évaluation" else "Note moyenne · ${row.optString("rating_mean")}/5 ($count avis)")
            }
            Text("Historique des révisions",style=MaterialTheme.typography.titleMedium)
            history(rows,row).forEach{version->TextButton({selected=version}){Text(title(version))}}
        }
        if(area=="reviews") {
            StatusLabel(dict.getValue(row.value("decision").ifBlank { "Pending" }))
            DetailLine("Réponse pédagogique", (if(row.optBoolean("is_fictional")) "Support pédagogique · sans validation médicale\n" else "")+
                row.value("title")+"\n"+row.value("content_text"))
            DetailLine("Source",row.value("source_reference"))
            val votes = row.optInt("rating_count")
            DetailLine("Avis des utilisatrices",if(votes==0) "Aucun avis" else "${row.value("rating_mean")}/5 · $votes avis")
            if(!row.isNull("reviewed_at")) DetailLine("Mon dernier avis",shortDate(row.value("reviewed_at")))
        }
        if(area=="safety"&&!row.isNull("resolution_seconds")){
            val seconds=row.optLong("resolution_seconds")
            DetailLine("Délai de résolution","${seconds/3600} h ${seconds/60%60} min ${seconds%60} s")
        }
        if(area=="deletions"&&row.isNull("closed_at")){
            OutlinedButton({run{consents=api.request(path+"/"+row.value(id)+"/consents",token=session.token).getJSONArray("items").rows()}},enabled=!busy){Text("Consulter les consentements")}
            consents?.let { records ->
                if(records.isEmpty())Text("Aucun consentement enregistré.")
                records.forEach { DetailLine("Référence du texte · "+it.value("consent_version").removePrefix("v"),consentLine(it)) }
            }
            var masked by remember(row) { mutableStateOf<String?>(null) }
            var confirmRead by remember(row) { mutableStateOf(false) }
            OutlinedButton({confirmRead=true},enabled=!busy){Text("Vérifier le compte de la demande")}
            masked?.let { Text(it) }
            if(confirmRead) AlertDialog(
                onDismissRequest={confirmRead=false},
                title={Text("Vérification avant suppression")},
                text={Text("Cet accès est journalisé. Le pseudonyme et les deux derniers chiffres du téléphone permettent de vérifier la demande.")},
                confirmButton={TextButton({
                    confirmRead=false
                    run {
                        val reason=JSONObject().put("purpose","Verify deletion request")
                        val identity=api.request(path+"/"+row.value(id)+"/identity","POST",reason,session.token)
                        masked=identity.optString("display_name","—")+" · ••••••"+identity.getString("phone_suffix")
                    }
                }){Text("Vérifier")}},
                dismissButton={TextButton({confirmRead=false}){Text("Annuler")}}
            )
        }
        val allowed=when(area){
            "reviews"->listOf("evaluate")
            "knowledge"->editorialActions(session.area,row)
            "directory"->listOf("edit","verify")
            "safety"->if(row.value("event_status")!="Closed"&&row.value("reviewer_id") in listOf("",staff))listOf("update") else emptyList()
            else->if(row.isNull("closed_at"))listOf("close") else emptyList()
        }
        for(key in allowed)Button({action=key},Modifier.fillMaxWidth(),enabled=!busy){Text(actions.getValue(key))}
    }
}
