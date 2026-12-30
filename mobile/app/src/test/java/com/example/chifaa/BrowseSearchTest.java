package com.example.chifaa;

import org.json.*;
import org.junit.*;
import java.util.*;
import static org.junit.Assert.*;
import static com.example.chifaa.Json.*;
import com.example.chifaa.data.PatientRepository;

public class BrowseSearchTest {
    @Test public void libraryMatchesVisibleWordsOnly() {
        JSONObject card = json("title","Mieux décrire la fatigue","content_id","ate",
                "content_text","atelier","source_reference","atelier");
        assertFalse(Browse.matches(card,true,Browse.words("ate"),"Fatigue","Français"));
        assertTrue(Browse.matches(card,true,Browse.words("DECR fat"),"Fatigue","Français"));
        assertTrue(Browse.matches(card,true,Browse.words("ate"),"Ateliers","Français"));
    }

    @Test public void directoryCombinesNameServiceAndLocation() {
        JSONObject org = json("org_name","Centre Amel","address","Tunis\nhttps://atelier.example");
        assertTrue(Browse.matches(org,false,Browse.words("amel tun psy"),"Psychologie","Tunis"));
        assertFalse(Browse.matches(org,false,Browse.words("amel sousse"),"Psychologie","Tunis"));
        assertFalse(Browse.matches(org,false,Browse.words("ate"),"Psychologie","Tunis"));
        assertTrue(Browse.matches(org,false,Browse.words("دَع"),"دعم","تونس"));
    }
}
