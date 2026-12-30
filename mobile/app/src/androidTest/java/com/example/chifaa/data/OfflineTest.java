package com.example.chifaa.data;

import androidx.room.Room;
import androidx.test.core.app.ApplicationProvider;
import com.example.chifaa.BuildConfig;
import org.json.*;
import org.junit.*;
import java.io.IOException;
import static org.junit.Assert.*;

public class OfflineTest {
    private PublicCache db;

    @Before public void setup() {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(),PublicCache.class).build();
    }

    @After public void close() { db.close(); }

    JSONObject article(String id) throws JSONException {
        return new JSONObject().put("content_id",id).put("language","French")
                .put("approval_status","Clinically approved").put("review_date","2020-01-01")
                .put("expiry_date",PatientRepository.today());
    }

    PatientRepository disconnected() {
        return new PatientRepository((path, token) -> { throw new IOException("offline"); },db.documents());
    }

    @Test public void onlyViewedAndEligibleContentIsAvailableAfterRestart() throws Exception {
        JSONObject one = article("1"), two = article("2");
        JSONObject response = new JSONObject().put("items",new JSONArray().put(one).put(two));
        PatientRepository online = new PatientRepository((path,token) -> response,db.documents());
        assertEquals(2,online.list("/library","test").items.size());
        assertEquals(0,new JSONObject(db.documents().read(BuildConfig.CHIFAA_API_URL+"/library"))
                .getJSONArray("items").length());
        online.viewed(two);
        PatientRepository.Listing cached = disconnected().list("/library","test");
        assertTrue(cached.offline);
        assertEquals(1,cached.items.size());
        assertEquals("2",cached.items.get(0).getString("content_id"));
        two.put("approval_status","Draft");
        online.list("/library","test");
        assertEquals(0,new JSONObject(db.documents().read(BuildConfig.CHIFAA_API_URL+"/library"))
                .getJSONArray("items").length());
    }

    @Test public void legacyDirectorySurvivesConnectionLossAndRefresh() throws Exception {
        PublicCache.Entry entry = new PublicCache.Entry();
        entry.bucket = BuildConfig.CHIFAA_API_URL+"/directory";
        entry.payload = "[{\"org_name\":\"Ancien\"}]";
        db.documents().put(entry);
        PatientRepository.Listing old = disconnected().list("/directory","test");
        assertTrue(old.offline);
        assertEquals("Ancien",old.items.get(0).getString("org_name"));
        JSONObject data = new JSONObject().put("items",new JSONArray().put(new JSONObject().put("org_name","Nouveau")));
        PatientRepository online = new PatientRepository((path, token) -> data,db.documents());
        assertFalse(online.list("/directory","test").offline);
        assertEquals("Nouveau",disconnected().list("/directory","test").items.get(0).getString("org_name"));
        assertFalse(db.documents().read(entry.bucket).contains("test"));
    }

    @Test public void privateEndpointsAreNeverReadFromCache() throws Exception {
        try {
            disconnected().list("/health-space","test");
            fail("Private path accepted");
        } catch (IllegalArgumentException expected) {
            assertNull(db.documents().read(BuildConfig.CHIFAA_API_URL + "/health-space"));
        }
    }

    @Test public void invalidSessionsMustNotFallBackToPublicCache() throws Exception {
        PublicCache.Entry existing = new PublicCache.Entry();
        existing.bucket = BuildConfig.CHIFAA_API_URL+"/directory";
        existing.payload = "[{}]";
        db.documents().put(existing);
        PatientRepository repo = new PatientRepository((path,token) -> {
            throw new ChifaaApi.ApiFailure("AUTH_REQUIRED");
        },db.documents());
        try {
            repo.list("/directory","test");
            fail("An authentication failure must reach the session controller");
        } catch (ChifaaApi.ApiFailure expected) {
            assertEquals("AUTH_REQUIRED",expected.getMessage());
        }
    }
}
