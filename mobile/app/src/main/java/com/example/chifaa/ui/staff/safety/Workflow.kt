package com.example.chifaa.ui.staff.safety

import org.json.JSONObject

val event=linkedMapOf("reviewer_id" to "Identifiant du référent","event_status" to "Statut","action_taken" to "Action réalisée","referral_outcome" to "Suite de l’orientation")
val levels=listOf("Critical","High","Medium","Low")
val steps=listOf("Open","In progress","Resolved","Closed")
fun transitions(row:JSONObject)=steps.dropWhile { it!=row.optString("event_status") }.take(2)