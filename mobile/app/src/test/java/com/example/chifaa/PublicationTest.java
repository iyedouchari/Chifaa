package com.example.chifaa;

import org.json.*;
import org.junit.*;
import java.util.*;
import static org.junit.Assert.*;
import static com.example.chifaa.Json.*;
import com.example.chifaa.data.PatientRepository;

public class PublicationTest {
    JSONObject article(String id) throws Exception {
        return new JSONObject().put("content_id",id).put("language","French")
                .put("approval_status","Clinically approved").put("review_date","2020-01-01")
                .put("expiry_date",PatientRepository.today());
    }

    @Test public void inclusiveExpiry() throws Exception {
        JSONObject article = article("A");
        assertEquals(Arrays.asList(article), PatientRepository.published(Arrays.asList(article)));
    }

    @Test public void invalidOrExpired() throws Exception {
        for (String date : Arrays.asList("2021-01-01","2099-02-30","null","")) {
            assertTrue(PatientRepository.published(Arrays.asList(article("A").put("expiry_date",date))).isEmpty());
        }
        assertTrue(PatientRepository.published(Arrays.asList(article("A").put("review_date",JSONObject.NULL))).isEmpty());
    }

    @Test public void eligibility() throws Exception {
        assertTrue(PatientRepository.published(Arrays.asList(article("A").put("approval_status","Draft"),
                article("B").put("language","unknown"))).isEmpty());
    }

    @Test public void arabic() throws Exception {
        assertEquals(2,PatientRepository.published(Arrays.asList(article("A").put("language","MSA"),
                article("B").put("language","Darija"))).size());
    }

    @Test public void replacement() throws Exception {
        JSONObject old = article("A").put("superseded_by","B"), next = article("B");
        assertEquals(Arrays.asList(next),PatientRepository.published(Arrays.asList(old,next)));
    }
}
