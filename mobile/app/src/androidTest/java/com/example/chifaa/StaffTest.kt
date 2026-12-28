package com.example.chifaa

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.*
import com.example.chifaa.ui.staff.home.*

class StaffTest {
    @After fun clearTestSession(){
        if(BuildConfig.CHIFAA_API_URL=="http://10.0.2.2:18080/api/v1")
            com.example.chifaa.data.SessionStore(androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().targetContext).clear()
    }
    @OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)
    @get:Rule val rule=createAndroidComposeRule<MainActivity>(effectContext=kotlinx.coroutines.Dispatchers.Main.immediate)
    private fun tap(text:String){
        rule.waitUntil(15000){ rule.onAllNodes(hasText(text) and hasClickAction() and isEnabled()).fetchSemanticsNodes().isNotEmpty() }
        rule.onAllNodes(hasText(text) and hasClickAction()).onFirst().performScrollTo().performClick()
    }
    private fun find(text:String){
        rule.waitUntil(15000){rule.onAllNodesWithText(text,substring=true).fetchSemanticsNodes().isNotEmpty()}
        rule.onAllNodesWithText(text,substring=true).onFirst().performScrollTo().performClick()
    }
    private fun confirm(){
        tap("Confirmer")
        rule.waitUntil(15000){rule.onAllNodesWithText("Modification enregistrée.").fetchSemanticsNodes().isNotEmpty()}
    }
    @Test fun fourRoles(){
        Assume.assumeTrue(BuildConfig.CHIFAA_API_URL=="http://10.0.2.2:18080/api/v1")
        for(role in listOf("content","clinical","safety","data")){
            val areas=rights.getValue(role)
            tap("Espace équipe")
            rule.waitUntil(10000){rule.onAllNodes(hasSetTextAction()).fetchSemanticsNodes().size==2}
            rule.onAllNodes(hasSetTextAction())[0].performTextInput(role)
            rule.onAllNodes(hasSetTextAction())[1].performTextInput("navigation-test")
            tap("Se connecter")
            rule.waitUntil(15000){rule.onAllNodesWithText("Se déconnecter").fetchSemanticsNodes().isNotEmpty()}
            if(role=="content"){
                rule.waitForIdle()
                rule.activityRule.scenario.recreate()
                rule.waitForIdle()
            }
            for(area in areas){
                rule.onAllNodesWithText(titles.getValue(area)).onFirst().performScrollTo().performClick()
                tap("Actualiser")
                if(area=="knowledge"){
                    find("Atelier fictif")
                    if(role=="content"){
                        tap("Modifier")
                        confirm()
                        find("Atelier fictif")
                        tap("Soumettre à la relecture")
                        confirm()
                        find("À relire")
                    }else{
                        tap("Approuver")
                        confirm()
                        find("Atelier fictif · 1.0 · Approuvé")
                        tap("Retirer")
                        confirm()
                        find("Retiré")
                    }
                    tap("Retour")
                }
                if(area=="reviews"){
                    find("Accompagnement fictif")
                    tap("Évaluer la réponse")
                    tap("À réviser")
                    tap("Enregistrer mon avis")
                    rule.waitUntil(15000){rule.onAllNodesWithText("Modification enregistrée.").fetchSemanticsNodes().isNotEmpty()}
                    find("À réviser")
                    tap("Retour")
                }
                if(area=="directory"){
                    find("Vérification en retard")
                    tap("Modifier")
                    confirm()
                    find("Relais fictif")
                    tap("Vérifier")
                    confirm()
                    rule.onNodeWithText("Vérification en retard",substring=true).assertDoesNotExist()
                }
                if(area=="safety"){
                    find("Critique")
                    tap("Attribuer et mettre à jour")
                    tap("Ouverte")
                    rule.onNodeWithText("En cours").performClick()
                    confirm()
                    find("En cours")
                    tap("Retour")
                }
                if(area=="deletions"){
                    find("En attente")
                    tap("Consulter les consentements")
                    rule.waitUntil(10000){rule.onAllNodesWithText("Service ·",substring=true).fetchSemanticsNodes().isNotEmpty()}
                    tap("Traiter la demande")
                    rule.onNode(hasSetTextAction()).performTextInput("Essai isolé")
                    tap("Traitement")
                    rule.onNodeWithText("Supprimer définitivement le compte").performClick()
                    rule.onNode(isToggleable()).performScrollTo().performClick()
                    tap("Supprimer définitivement")
                    find("Clôturée")
                    tap("Retour")
                }
                tap("Retour")
            }
            for(key in titles.keys-areas.toSet())rule.onNodeWithText(titles.getValue(key)).assertDoesNotExist()
            tap("Se déconnecter")
            rule.waitUntil(10000){rule.onAllNodesWithText("Bienvenue sur CHIFAA").fetchSemanticsNodes().isNotEmpty()}
        }
    }
}
