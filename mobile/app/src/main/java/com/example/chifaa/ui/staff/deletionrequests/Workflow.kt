package com.example.chifaa.ui.staff.deletionrequests

import org.json.JSONObject

val closure=mapOf("outcome" to "Décision motivée sans données personnelles","delete_account" to "Traitement")
fun consentLine(r:JSONObject):String {
    val purpose=mapOf("Service use" to "Service","Health data" to "Santé","Survey" to "Enquête")
    val status=mapOf("Given" to "Accordé","Declined" to "Refusé","Withdrawn" to "Retiré","Expired" to "Expiré")
    return listOf(purpose[r.optString("consent_purpose")],
        status[r.optString("consent_status")],r.optString("decided_at").take(10)).joinToString(" · ")
}