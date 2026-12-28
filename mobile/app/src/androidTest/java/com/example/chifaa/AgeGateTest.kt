package com.example.chifaa

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.*
import org.junit.Rule
import org.junit.Test

class AgeGateTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()

    @Test fun backFromBothLogins(){
        for(label in listOf("Se connecter","Espace équipe")){
            rule.onNodeWithText(label).performScrollTo().performClick()
            rule.waitUntil(10000){rule.onAllNodes(hasSetTextAction()).fetchSemanticsNodes().isNotEmpty()}
            if(label=="Se connecter")rule.onNodeWithText(rule.activity.getString(R.string.send_code)).assertIsNotEnabled()
            rule.waitForIdle()
            rule.runOnUiThread{rule.activity.onBackPressedDispatcher.onBackPressed()}
            rule.waitUntil(10000){rule.onAllNodesWithText("Bienvenue sur CHIFAA").fetchSemanticsNodes().isNotEmpty()}
        }
    }

    @Test fun frenchOnly() {
        rule.onNodeWithText("Bienvenue sur CHIFAA").assertIsDisplayed()
        rule.onNodeWithText("Français").assertDoesNotExist()
    }

    @Test fun minorCannotContinueToPhoneScreen() {
        rule.onNodeWithText("Créer un compte").performScrollTo().performClick()
        rule.waitForIdle()
        rule.onNodeWithText(rule.activity.getString(R.string.age_no)).performScrollTo().performClick()
        rule.onNodeWithText(rule.activity.getString(R.string.minor_title)).assertIsDisplayed()
        rule.onNodeWithText(rule.activity.getString(R.string.phone)).assertDoesNotExist()
    }
}
