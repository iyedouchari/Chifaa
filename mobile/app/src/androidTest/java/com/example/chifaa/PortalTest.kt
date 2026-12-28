package com.example.chifaa

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.*
import org.junit.Assume.assumeTrue

class PortalTest {
    @After fun clearTestSession(){
        if(BuildConfig.CHIFAA_API_URL=="http://10.0.2.2:18080/api/v1")
            com.example.chifaa.data.SessionStore(androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().targetContext).clear()
    }
    @OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)
    @get:Rule val rule=createAndroidComposeRule<MainActivity>(effectContext=kotlinx.coroutines.Dispatchers.Main.immediate)
    private fun node(id:Int):SemanticsNodeInteraction {
        val title=rule.activity.getString(id)
        rule.waitUntil(12000){rule.onAllNodesWithText(title).fetchSemanticsNodes().isNotEmpty()}
        return rule.onAllNodesWithText(title).onFirst()
    }
    private fun click(id:Int){
        val label = rule.activity.getString(id)
        val button = (hasText(label) or hasContentDescription(label)) and hasClickAction() and isEnabled()
        rule.waitUntil(20000){rule.onAllNodes(button).fetchSemanticsNodes().isNotEmpty()}
        rule.onAllNodes(button).onFirst().performScrollTo().performClick()
    }
    private fun awaitHome() {
        rule.waitUntil(12000) {
            rule.onAllNodesWithContentDescription(rule.activity.getString(R.string.profile_title)).fetchSemanticsNodes().isNotEmpty()
        }
    }
    private fun input(text:String){
        rule.waitUntil(12000){rule.onAllNodes(hasSetTextAction() and isEnabled()).fetchSemanticsNodes().size==1}
        rule.onNode(hasSetTextAction() and isEnabled()).performScrollTo().performTextReplacement(text)
    }
    private fun register(health:Boolean){
        assumeTrue(BuildConfig.CHIFAA_API_URL=="http://10.0.2.2:18080/api/v1")
        rule.onNodeWithText("Créer un compte").performScrollTo().performClick()
        click(R.string.age_yes)
        node(R.string.service_consent)
        node(R.string.health_consent)
        node(R.string.survey_consent)
        rule.onNodeWithText(rule.activity.getString(R.string.accept_choices)).assertIsNotEnabled()
        if(!health){
            click(R.string.service_consent)
            click(R.string.health_consent)
            node(R.string.health_consent).assertIsOn()
            click(R.string.health_consent)
            node(R.string.health_consent).assertIsOff()
        }
        click(if(health)R.string.accept_all else R.string.accept_choices)
        node(R.string.send_code)
        input(if(health)"00000002" else "00000001")
        click(R.string.send_code)
        node(R.string.verify_title)
        input("638204")
        click(R.string.verify)
        node(R.string.profile_title)
        fun choose(id:Int,value:String){
            rule.onNode(hasText(rule.activity.getString(id)) and hasClickAction()).performScrollTo().performClick()
            rule.onNodeWithText(value).performClick()
        }
        choose(R.string.age_band,"30–39")
        choose(R.string.governorate,"Tunis")
        click(R.string.save)
        node(R.string.home_title)
    }
    @Test fun registrationAndProfile(){
        val started=System.currentTimeMillis()
        register(false)
        rule.onNodeWithContentDescription(rule.activity.getString(R.string.profile_title)).assertHasClickAction().assert(SemanticsMatcher.keyNotDefined(androidx.compose.ui.semantics.SemanticsProperties.Text))
        click(R.string.profile_title)
        node(R.string.edit_profile)
        androidx.test.espresso.Espresso.pressBack()
        awaitHome()
        rule.onNodeWithText(rule.activity.getString(R.string.space)).assertDoesNotExist()
        click(R.string.profile_title)
        click(R.string.edit_profile)
        node(R.string.save)
        rule.onNodeWithText("Tunis").performScrollTo().performClick()
        rule.onNodeWithText("Ariana").performClick()
        input("Lina")
        click(R.string.save)
        val welcomeName = rule.activity.getString(R.string.personal_welcome, "Lina")
        rule.waitUntil(12000){rule.onAllNodesWithText(welcomeName).fetchSemanticsNodes().isNotEmpty()}
        rule.onNodeWithContentDescription(rule.activity.getString(R.string.profile_title)).assertTextEquals("L")
        click(R.string.profile_title)
        node(R.string.edit_profile)
        rule.onNodeWithText("L").assertExists()
        rule.onNodeWithText("Lina").assertExists()
        rule.onNodeWithText("Ariana",substring=true).assertExists()
        click(R.string.logout)
        rule.waitUntil(10000){rule.onAllNodesWithText("Se connecter").fetchSemanticsNodes().isNotEmpty()}
        Thread.sleep((70000L-(System.currentTimeMillis()-started)).coerceAtLeast(0))
        // Reopening after the cooldown must not restore a signed-out account.
        rule.waitForIdle()
        rule.activityRule.scenario.recreate()
        rule.waitForIdle()
        val signIn=hasText("Se connecter") and hasClickAction()
        rule.waitUntil(15000){rule.onAllNodes(signIn).fetchSemanticsNodes().isNotEmpty()}
        rule.onNode(signIn).performScrollTo().performClick()
        node(R.string.send_code)
        input("00000001")
        rule.onNode(isToggleable()).performScrollTo().performClick()
        click(R.string.send_code)
        node(R.string.verify_title)
        input("123123")
        click(R.string.verify)
        node(R.string.error_code)
        input("638204")
        click(R.string.verify)
        rule.waitUntil(12000){rule.onAllNodesWithText(welcomeName).fetchSemanticsNodes().isNotEmpty()}
        rule.waitForIdle()
        rule.activityRule.scenario.recreate()
        rule.waitForIdle()
        rule.waitUntil(15000){rule.onAllNodesWithText(welcomeName).fetchSemanticsNodes().isNotEmpty()}
        click(R.string.profile_title)
        node(R.string.edit_profile)
        rule.onNodeWithText("Lina",substring=true).assertExists()
        click(R.string.logout)
        rule.waitUntil(10000){rule.onAllNodesWithText("Créer un compte").fetchSemanticsNodes().isNotEmpty()}
    }

    @Test fun portal(){
        register(true)
        click(R.string.space)
        click(R.string.journey)
        node(R.string.save)
        rule.runOnUiThread{rule.activity.onBackPressedDispatcher.onBackPressed()}
        click(R.string.journey)
        click(R.string.save)
        node(R.string.journey)
        click(R.string.checkin)
        rule.onNodeWithText("Fatigue").performScrollTo().performClick()
        click(R.string.save)
        node(R.string.chart)
        rule.onNodeWithText("Fatigue",substring=true).assertExists()
        click(R.string.back)
        awaitHome()
        for(destination in listOf(R.string.library,R.string.directory)){
            click(destination)
            node(R.string.reload)
            rule.waitUntil(15000){rule.onAllNodes(hasText(rule.activity.getString(R.string.reload)) and isEnabled()).fetchSemanticsNodes().isNotEmpty()}
            rule.onNodeWithText(rule.activity.getString(R.string.auth_missing)).assertDoesNotExist()
            click(R.string.back)
            awaitHome()
        }
        click(R.string.chat)
        rule.waitUntil(15000){rule.onAllNodes(hasText(rule.activity.getString(R.string.new_chat)) and isEnabled()).fetchSemanticsNodes().isNotEmpty()}
        click(R.string.new_chat)
        node(R.string.write)
        input("TEST_DETRESSE")
        click(R.string.send)
        node(R.string.rate)
        rule.onNodeWithContentDescription("Note 5 sur 5").performScrollTo().performClick()
        rule.waitUntil(15000){rule.onAllNodes(hasContentDescription("Note 5 sur 5") and isSelected()).fetchSemanticsNodes().isNotEmpty()}
        click(R.string.back)
        awaitHome()
        rule.onNodeWithText("Données").performClick()
        node(R.string.consents_title)
        rule.waitUntil(12000){rule.onAllNodes(hasText(rule.activity.getString(R.string.health_consent)) and isEnabled()).fetchSemanticsNodes().isNotEmpty()}
        click(R.string.export_data)
        node(R.string.back)
        rule.onNodeWithText("JSON").performScrollTo().performClick()
        rule.onNodeWithText("CSV").performClick()
        click(R.string.back)
        click(R.string.delete_account)
        click(R.string.delete_account)
        node(R.string.confirm).performClick()
        rule.waitUntil(15000){rule.onAllNodesWithText("REQ-",substring=true).fetchSemanticsNodes().isNotEmpty()}
        click(R.string.health_consent)
        click(R.string.withdraw)
        node(R.string.confirm).performClick()
        node(R.string.consents_title)
        click(R.string.back)
        awaitHome()
        rule.onNodeWithText(rule.activity.getString(R.string.space)).assertDoesNotExist()
        click(R.string.profile_title)
        click(R.string.logout)
        rule.waitUntil(10000){rule.onAllNodesWithText("Créer un compte").fetchSemanticsNodes().isNotEmpty()}
    }
}
