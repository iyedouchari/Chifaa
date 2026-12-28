package com.example.chifaa.ui.staff.knowledge

import org.json.JSONObject

val article=linkedMapOf("title" to "Titre","topic" to "Thème","content_text" to "Contenu","language" to "Langue",
    "source_type" to "Type de source","source_reference" to "Référence","evidence_level" to "Niveau de preuve",
    "local_applicability" to "Applicabilité locale","content_version" to "Révision (1.0)","expiry_date" to "Expiration (AAAA-MM-JJ)")
val review=linkedMapOf("review_date" to "Relecture (AAAA-MM-JJ)","expiry_date" to article.getValue("expiry_date"))
fun editorialActions(role:String,r:JSONObject):List<String>{
    val approved=r.optString("approval_status")=="Clinically approved"
    val draft=r.optString("approval_status")=="Draft"
    val submitted=r.optString("queue")=="review"
    return when{
        role=="clinical"&&draft&&submitted->listOf("approve")
        role=="clinical"&&approved->listOf("retire")
        role=="content"&&draft&&!submitted->listOf("edit","submit")
        role=="content"&&approved&&r.isNull("superseded_by")&&!r.optBoolean("has_revision")->listOf("version")
        else->emptyList()
    }
}
fun history(rows:List<JSONObject>,selected:JSONObject):List<JSONObject>{
    val chain=mutableSetOf(selected.getString("content_id"))
    do {
        val count=chain.size
        rows.forEach { r->
            val id=r.getString("content_id")
            if(!r.isNull("previous_id")){
                val parent=r.getString("previous_id")
                if(id in chain||parent in chain)chain.addAll(listOf(id,parent))
            }
        }
    }while(chain.size>count)
    return rows.filter {it.getString("content_id") in chain}
}
