package com.example.chifaa

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import org.json.JSONObject
import org.junit.Rule
import org.junit.Test

class HealthUiTest {
    @get:Rule val rule = createComposeRule()

    @Test fun historyAndDatedEntry() {
        val data = JSONObject("""{"catalogue":{"effects":[],"phases":[]},"history":[{"date":"2024-03-05","effects":[]}],"profile":{}}""")
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        var sent = ""
        rule.setContent {
            Column(Modifier.verticalScroll(rememberScrollState())) { HealthSpace(data,false) { path, body -> sent = path + body.getString("date") } }
        }
        rule.onNodeWithText("Aucun effet enregistré (sélection vide).").assertExists()
        rule.onNodeWithText("Voir le détail").performScrollTo().performClick()
        rule.onNodeWithText("Détail du bilan").assertExists()
        rule.onNodeWithText("Fermer").performClick()
        rule.onNodeWithText(context.getString(R.string.checkin)).performClick()
        rule.onNode(hasSetTextAction()).performTextReplacement("2024-02-30")
        rule.onNodeWithText(context.getString(R.string.save)).assertIsNotEnabled()
        rule.onNode(hasSetTextAction()).performTextReplacement("2024-02-29")
        rule.onNodeWithText(context.getString(R.string.save)).performScrollTo().performClick()
        rule.runOnIdle { org.junit.Assert.assertEquals("/checkins2024-02-29",sent) }
    }

    @Test fun inspectActualEffectsAndMissingData(){
        val data=JSONObject("""{"catalogue":{"effects":[{"code":"A","fr":"Effet A"},{"code":"B","fr":"Effet B"}]},
            "history":[{"date":"2024-04-08","effects":["A","B"]},{"date":"2024-04-09","effects":null}],
            "profile":{"treatments":[]}}""")
        rule.setContent {
            Column(Modifier.verticalScroll(rememberScrollState())){HealthSpace(data,false){_,_->}}
        }
        rule.onNodeWithText("2 effets").assertExists()
        rule.onNodeWithText("N/D").assertExists()
        rule.onNodeWithText("Données sur les effets indisponibles.").assertExists()
        rule.onNodeWithText("Effet A · Effet B").performScrollTo().performClick()
        rule.onNodeWithText("• Effet A").assertExists()
        rule.onNodeWithText("• Effet B").assertExists()
        rule.onNodeWithText("Fermer").performClick()
        rule.onNodeWithText("Fertilité").performScrollTo().performClick()
        rule.onNodeWithText("Oui").performScrollTo().performClick()
        rule.onNodeWithText("Enregistrer").assertIsEnabled()
    }
}
