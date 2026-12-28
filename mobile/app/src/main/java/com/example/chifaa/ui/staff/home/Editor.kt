package com.example.chifaa.ui.staff.home

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.unit.dp
import com.example.chifaa.*
import com.example.chifaa.R
import com.example.chifaa.data.*
import com.example.chifaa.ui.staff.knowledge.*
import com.example.chifaa.ui.staff.directory.*
import com.example.chifaa.ui.staff.safety.*
import com.example.chifaa.ui.staff.deletionrequests.*
import org.json.*

val roles=mapOf("admin" to "Administrateur","content" to "Équipe contenu","clinical" to "Relecteur clinique","data" to "Responsable des données","safety" to "Référent sécurité")
val rights=mapOf("admin" to emptyList<String>(),"clinical" to listOf("knowledge","reviews"),"content" to listOf("knowledge","directory"),"data" to listOf("deletions"),"safety" to listOf("safety"))
val titles=mapOf("reviews" to "Réponses du compagnon","knowledge" to "Bibliothèque","directory" to "Annuaire","deletions" to "Suppressions et consentements","safety" to "Alertes de sécurité")
val ids=mapOf("reviews" to "content_id","knowledge" to "content_id","directory" to "org_id","deletions" to "request_id","safety" to "event_id")
val actions=mapOf("evaluate" to "Évaluer la réponse","edit" to "Modifier","version" to "Nouvelle révision","approve" to "Approuver","retire" to "Retirer",
    "close" to "Traiter la demande","update" to "Attribuer et mettre à jour","verify" to "Vérifier","submit" to "Soumettre à la relecture","create" to "Ajouter")
val labels=article+review+service+event+closure+mapOf("approval_status" to "État","clinical_reviewer" to "Relecteur",
    "flagged_at" to "Signalement","trigger_type" to "Déclencheur","severity" to "Gravité","resolved_at" to "Résolution",
    "received_at" to "Réception","closed_at" to "Clôture","handled_by" to "Responsable")
val translations=mapOf("Suitable" to "Adaptée","Revise" to "À réviser","Pending" to "À évaluer",
    "Draft" to "Brouillon","Clinically approved" to "Approuvé","Retired" to "Retiré",
    "Critical" to "Critique","High" to "Élevé","Medium" to "Moyen","Low" to "Faible","Moderate" to "Modéré","Expert opinion" to "Avis expert",
    "Open" to "Ouverte","In progress" to "En cours","Resolved" to "Résolue","Closed" to "Clôturée",
    "Resource shared" to "Ressource partagée","Human contacted" to "Personne contactée","Referral" to "Orientation","None needed" to "Aucune action requise",
    "Contacted" to "Contact établi","Attended" to "Rendez-vous honoré","Declined" to "Refusé","Unknown" to "Inconnu","N/A" to "Sans objet",
    "French" to "Français","MSA" to "Arabe standard","Darija" to "Darija","Phone call" to "Appel","Site visit" to "Visite","Partner confirmation" to "Confirmation partenaire",
    "Applies" to "Applicable","Needs adaptation" to "À adapter","Not applicable" to "Non applicable",
    "Free" to "Gratuit","Covered by CNAM" to "Pris en charge par la CNAM","Paid" to "Payant",
    "yes" to "Supprimer définitivement le compte","no" to "Clôturer sans suppression")
@Composable
fun dictionary()=translations+governorates.zip(stringArrayResource(R.array.governorate_labels).toList())+
    categories.zip(stringArrayResource(R.array.public_categories).toList())
internal fun staffLabel(id: String): String {
    val code = Regex("^(?:DEMO|TEST)-([A-Z0-9]+)$", RegexOption.IGNORE_CASE).matchEntire(id)
    return if (code == null) id else "Équipe · "+code.groupValues[1]
}

fun JSONObject.value(key:String)=if(isNull(key)) "" else getString(key)
val langs=listOf("French","Darija","MSA")
@Composable
fun Editor(area:String,action:String,row:JSONObject,staff:String,busy:Boolean,reviewers:List<String>,submit:(JSONObject)->Unit){
    if (action=="evaluate") {
        var decision by remember(row) { mutableStateOf(row.value("decision")) }
        Text("Évaluer la réponse", style=MaterialTheme.typography.titleLarge)
        Text("Votre avis porte sur la révision "+row.value("content_version").removePrefix("v")+". Il est indépendant des notes des utilisatrices et de la publication.")
        listOf("Suitable","Revise").forEach { option ->
            OutlinedCard(onClick={ decision=option },enabled=!busy,modifier=Modifier.fillMaxWidth()) {
                Row(verticalAlignment=androidx.compose.ui.Alignment.CenterVertically) {
                    RadioButton(selected=decision==option,onClick=null,modifier=Modifier.padding(14.dp))
                    Text(translations.getValue(option))
                }
            }
        }
        Button({submit(JSONObject().put("decision",decision))},Modifier.fillMaxWidth(),enabled=!busy && decision.isNotBlank()){
            Text("Enregistrer mon avis")
        }
        return
    }
    val fields=when(action){
        "approve"->review
        "verify"->service.filterKeys { it=="verification_method" }
        "update"->event
        "close"->closure
        "submit","retire"->emptyMap()
        else->if(area=="knowledge")article else service
    }
    val choices=mapOf("language" to langs,"governorate" to governorates,"service_type" to categories,
        "evidence_level" to listOf("High","Moderate","Low","Expert opinion"),
        "local_applicability" to listOf("Applies","Needs adaptation","Not applicable"),
        "cost" to listOf("Free","Covered by CNAM","Paid","Unknown"),"verification_method" to methods,
        "event_status" to transitions(row),"action_taken" to listOf("Resource shared","Human contacted","Referral","None needed"),
        "referral_outcome" to listOf("Contacted","Attended","Declined","Unknown","N/A"),"delete_account" to listOf("no","yes"))
    val dict=dictionary()
    val values=remember { mutableStateMapOf<String,String>().apply {
        for(k in fields.keys)put(k,when(k){
            "reviewer_id"->staff
            "language"->row.value(k).ifEmpty{"French"}
            "review_date"->today()
            "content_version"->if(action=="version")"" else row.value(k).removePrefix("v").ifEmpty{"1.0"}
            "languages"->""
            else->row.value(k)
        })
    } }
    var selected by remember{mutableStateOf(langs.filter{row.optJSONArray("languages")?.toString()?.contains(it)==true})}
    Text(actions.getValue(action),style=MaterialTheme.typography.titleLarge)
    if(action=="approve") StatusLabel("Relecteur · ${staffLabel(staff)}")
    if(action=="update") Text("Pour transférer une alerte, choisissez le référent qui prendra la suite.")
    fields.forEach { (k,label)->
        val options=choices[k]
        val v=values.getValue(k)
        if(k=="reviewer_id"){
            Choice(label,reviewers,reviewers.map { if(it==staff) "Moi · ${staffLabel(it)}" else staffLabel(it) },v){values[k]=it}
        }else if(k=="languages"){
            Text(label)
            for(lang in langs)Row(verticalAlignment=androidx.compose.ui.Alignment.CenterVertically){
                Checkbox(lang in selected,{selected=if(it) selected+lang else selected-lang})
                Text(dict.getValue(lang))
            }
        }else if(options!=null) Choice(label,options,options.map{dict[it]?:it},v){values[k]=it}
        else OutlinedTextField(v,{values[k]=it},Modifier.fillMaxWidth(),label={Text(label)},minLines=if(k=="content_text")4 else 1)
    }
    val deleting=values["delete_account"]=="yes"
    var confirmed by remember{mutableStateOf(false)}
    if(deleting){
        Text("Cette suppression est irréversible.",color=MaterialTheme.colorScheme.error)
        Row(verticalAlignment=androidx.compose.ui.Alignment.CenterVertically){
            Checkbox(confirmed,{confirmed=it})
            Text("Je confirme la suppression du compte")
        }
    }
    val valid=fields.keys.all{when(it){
        "content_version"->values[it]?.trim()?.removePrefix("v")?.matches(Regex("[0-9]+[.][0-9]+"))==true &&
            values.getValue(it).trim().removePrefix("v").length<=9
        "languages"->selected.isNotEmpty()
        "referral_outcome"->true
        "action_taken"->values["event_status"] !in listOf("Resolved","Closed")||!values[it].isNullOrBlank()
        else->!values[it].isNullOrBlank()
    }}
    Button({
        val body=JSONObject()
        values.forEach{(k,v)->when(k){
            "languages"->body.put(k,JSONArray(selected))
            "content_version"->body.put(k,"v"+v.trim().removePrefix("v"))
            "delete_account"->body.put(k,deleting)
            else->if(v.isNotBlank())body.put(k,v.trim())
        }}
        submit(body)
    },Modifier.fillMaxWidth(),enabled=!busy&&valid&&(!deleting||confirmed)){
        Text(if(deleting)"Supprimer définitivement" else "Confirmer")
    }
}
