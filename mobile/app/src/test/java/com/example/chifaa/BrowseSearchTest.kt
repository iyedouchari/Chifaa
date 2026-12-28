package com.example.chifaa

import org.json.JSONObject
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BrowseSearchTest {
    @Test fun libraryMatchesVisibleWordsOnly() {
        val sheet = JSONObject().put("title", "Mieux décrire la fatigue")
            .put("content_id", "ate").put("content_text", "atelier").put("source_reference", "atelier")
        assertFalse(matchesSearch(sheet, true, searchWords("ate"), "Fatigue", "Français"))
        assertTrue(matchesSearch(sheet, true, searchWords("DECR fat"), "Fatigue", "Français"))
        sheet.put("title", "Atelierlilas")
        assertTrue(matchesSearch(sheet, true, searchWords("ate"), "Ateliers", "Français"))
    }

    @Test fun directoryCombinesNameServiceAndLocation() {
        val org = JSONObject().put("org_name", "Centre Amel").put("address", "Tunis\nhttps://atelier.example")
        assertTrue(matchesSearch(org, false, searchWords("amel tun psy"), "Psychologie", "Tunis"))
        assertFalse(matchesSearch(org, false, searchWords("amel sousse"), "Psychologie", "Tunis"))
        assertFalse(matchesSearch(org, false, searchWords("ate"), "Psychologie", "Tunis"))
        assertTrue(matchesSearch(org, false, searchWords("دَع"), "دعم", "تونس"))
    }
}
