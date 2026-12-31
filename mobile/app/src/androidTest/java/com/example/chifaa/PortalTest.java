package com.example.chifaa;

import org.json.*;
import org.junit.*;
import java.util.*;
import static org.junit.Assert.*;
import static com.example.chifaa.Json.*;
import android.app.*;
import android.view.*;
import android.widget.*;
import android.os.SystemClock;
import androidx.test.core.app.ActivityScenario;
import androidx.test.platform.app.InstrumentationRegistry;
import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.matcher.ViewMatchers.withText;
import static androidx.test.espresso.matcher.RootMatchers.isDialog;

public class PortalTest extends UiTest {
    void home() { await("profil",v -> s(R.string.profile_title).equals(v.getContentDescription()) && v.isClickable()); }

    void register(boolean health) {
        register(health, health ? "00000002" : "00000001");
    }

    void register(boolean health, String number) {
        Assume.assumeTrue(sandbox());
        tap(R.string.create_patient);
        tap(R.string.age_yes);
        see(R.string.service_consent);
        see(R.string.health_consent);
        see(R.string.survey_consent);
        enabled(R.string.accept_choices,false);
        if (!health) {
            tap(R.string.service_consent);
            tap(R.string.health_consent);
            assertTrue(((Switch)await("santé",v -> has(v,s(R.string.health_consent)))).isChecked());
            tap(R.string.health_consent);
            assertFalse(((Switch)await("santé",v -> has(v,s(R.string.health_consent)))).isChecked());
        }
        tap(health ? R.string.accept_all : R.string.accept_choices);
        see(R.string.send_code);
        type(number);
        tap(R.string.send_code);
        see(R.string.verify_title);
        type("638204");
        tap(R.string.verify);
        see(R.string.profile_title);
        choose(R.string.age_band,PatientGraph.BANDS[1]);
        choose(R.string.governorate,"Tunis");
        tap(R.string.save);
        home();
    }

    @Test public void registrationAndProfile() {
        long start = SystemClock.elapsedRealtime();
        register(false);
        tap(R.string.profile_title);
        see(R.string.edit_profile);
        back();
        home();
        absent(s(R.string.space));
        tap(R.string.profile_title);
        tap(R.string.edit_profile);
        tap("Tunis");
        option("Ariana");
        type("Lina");
        tap(R.string.save);
        home();
        see(s(R.string.personal_welcome,"Lina"));
        see("L");
        tap(R.string.profile_title);
        see("Lina");
        contains("Ariana");
        tap(R.string.logout);
        see(R.string.sign_in_patient);
        SystemClock.sleep(Math.max(0,70000-(SystemClock.elapsedRealtime()-start)));
        recreate();
        tap(R.string.sign_in_patient);
        type("00000001");
        absent(s(R.string.age_confirmation));
        tap(R.string.send_code);
        see(R.string.verify_title);
        type("123123");
        tap(R.string.verify);
        see(R.string.error_code);
        type("638204");
        tap(R.string.verify);
        home();
        recreate();
        home();
        tap(R.string.profile_title);
        see("Lina");
        tap(R.string.logout);
        see(R.string.create_patient);
    }

    @Test public void arabicAndFrenchNavigation() {
        Assume.assumeTrue(sandbox());
        scenario.onActivity(a -> {
            a.patient = new PatientGraph(a,false);
            a.patient.profile = json("preferred_language","MSA","display_name","ليلى");
            a.patient.home();
            assertTrue(a.ar);
            assertEquals(View.LAYOUT_DIRECTION_RTL,a.content.getLayoutDirection());
        });
        home();
        tap(R.string.profile_title);
        see("ليلى");
        back();
        home();
        scenario.onActivity(a -> {
            a.patient.profile = json("preferred_language","French");
            a.patient.home();
            assertFalse(a.ar);
            assertEquals(View.LAYOUT_DIRECTION_LTR,a.content.getLayoutDirection());
        });
        home();
    }

    @Test public void libraryDirectoryQuizAndConsentRecovery() throws Exception {
        register(true,"00000003");
        tap(R.string.library);
        see(R.string.reload);
        type("accomp");
        find("Accompagnement fictif");
        see(R.string.source);
        see(R.string.evidence);
        tap(R.string.all_items);
        see("accomp");
        back();
        home();

        tap(R.string.directory);
        see(R.string.reload);
        type("relais");
        find("Relais fictif");
        see(R.string.address);
        see(R.string.checked);
        back();
        back();
        home();

        find("Quiz");
        tap(R.string.directory);
        contains("Essayez encore");
        tap(R.string.library);
        contains("Bravo !");
        tap("Ouvrir la bibliothèque");
        see(R.string.reload);
        back();
        home();

        tap(R.string.space);
        tap(R.string.fertility_section);
        tap(activity.array(R.array.options)[0]);
        tap(R.string.save);
        see(R.string.checkin);
        tap(R.string.fertility_section);
        tap(R.string.fertility_articles);
        see(R.string.reload);
        back();
        see(R.string.fertility_articles);
        back();
        see(R.string.history);
        back();
        home();

        tap("Données");
        tap(R.string.health_consent);
        tap(R.string.withdraw);
        confirm();
        see(R.string.consents_title);
        back();
        home();
        absent(s(R.string.space));
        tap(R.string.chat);
        see(R.string.chat_consent);
        tap(R.string.privacy);
        tap(R.string.health_consent);
        tap(R.string.restore);
        confirm();
        see(R.string.consents_title);
        back();
        home();
        see(R.string.space);
        recreate();
        home();
        see(R.string.space);
        tap(R.string.chat);
        see(R.string.new_chat);
        back();
        tap(R.string.profile_title);
        tap(R.string.logout);
        see(R.string.create_patient);
    }

    @Test public void offlineThenReconnectOnAnIsolatedEmulator() throws Exception {
        Assume.assumeTrue(sandbox() && "true".equals(
                InstrumentationRegistry.getArguments().getString("networkFixture")));
        Assume.assumeTrue(android.os.Build.VERSION.SDK_INT >= 31 && android.os.Build.MODEL.contains("sdk_gphone"));
        register(true, "00000006");
        tap(R.string.library);
        find("Accompagnement fictif");
        see(R.string.source);
        activity.io.submit(() -> {}).get(5,java.util.concurrent.TimeUnit.SECONDS);
        back();
        back();
        home();
        tap(R.string.directory);
        see("Relais fictif");
        back();
        home();

        assertEquals("disabled",airplane(""));
        try {
            airplane("enable");
            waitForNetwork(false);
            tap(R.string.library);
            see(R.string.offline_info);
            see("Accompagnement fictif");
            back();
            tap(R.string.directory);
            see(R.string.offline_info);
            see("Relais fictif");
        } finally {
            airplane("disable");
            waitForNetwork(true);
        }
        await("annuaire synchronisé",v -> has(v,"Relais fictif") &&
                search(activity.content, x -> has(x,s(R.string.offline_info))) == null);
        see(R.string.reload);
        back();
        home();
        tap(R.string.profile_title);
        tap(R.string.logout);
        see(R.string.create_patient);
    }

    private String airplane(String mode) throws Exception {
        try (android.os.ParcelFileDescriptor pipe = InstrumentationRegistry.getInstrumentation().getUiAutomation()
                     .executeShellCommand("cmd connectivity airplane-mode " + mode);
             java.io.InputStream stream = new android.os.ParcelFileDescriptor.AutoCloseInputStream(pipe);
             java.util.Scanner result = new java.util.Scanner(stream,"UTF-8").useDelimiter("\\A")) {
            return result.hasNext() ? result.next().trim() : "";
        }
    }

    private void waitForNetwork(boolean available) {
        android.net.ConnectivityManager manager = activity.getSystemService(android.net.ConnectivityManager.class);
        long limit = SystemClock.elapsedRealtime()+15000;
        while (SystemClock.elapsedRealtime() < limit) {
            if ((manager.getActiveNetwork() != null) == available) return;
            SystemClock.sleep(100);
        }
        fail("État réseau inattendu sur l’émulateur");
    }

    @Test public void serviceRenewalAndRevokedSession() throws Exception {
        register(true,"00000007");
        String token = activity.token;
        String version = activity.patient.version;
        // Simulate a change made in a second session on the isolated server.
        activity.api.request("/consents/Service%20use","PUT",
                json("given",false,"version",version),token);
        recreate();
        see(R.string.renew_service);
        enabled(R.string.accept,false);
        tap(R.string.service_consent);
        enabled(R.string.accept,true);
        tap(R.string.accept);
        home();

        // The stored session must not reopen patient views after remote logout.
        activity.api.request("/auth/logout","POST",json(),token);
        tap(R.string.library);
        see(R.string.sign_in_patient);
        scenario.onActivity(a -> assertTrue(a.token.isEmpty()));
        recreate();
        see(R.string.sign_in_patient);
    }

    @Test public void savedLanguageAndMandatoryServiceWithdrawal() {
        register(false,"00000005");
        press(await("langue",v -> v.getId() == R.id.locale));
        home();
        scenario.onActivity(a -> assertTrue(a.ar));
        recreate();
        home();
        scenario.onActivity(a -> assertTrue(a.ar));
        press(await("langue",v -> v.getId() == R.id.locale));
        home();
        scenario.onActivity(a -> assertFalse(a.ar));
        tap("Données");
        see(R.string.consents_title);
        tap(R.string.service_consent);
        see(R.string.warning_service);
        tap(R.string.withdraw);
        confirm();
        see(R.string.create_patient);
        recreate();
        see(R.string.sign_in_patient);
    }

    @Test public void identityBelongsToTheSelectedSandboxRequest() {
        register(false, "00000004");
        tap(R.string.profile_title);
        tap(R.string.edit_profile);
        type("Essai liaison");
        tap(R.string.save);
        home();
        tap("Données");
        tap(R.string.delete_account);
        tap(R.string.delete_account);
        confirm();
        TextView receipt = (TextView) await("demande", view -> view instanceof TextView &&
                ((TextView)view).getText().toString().contains("REQ-"));
        String text = receipt.getText().toString();
        String request = text.substring(text.indexOf("REQ-")).trim();
        back();
        home();
        tap(R.string.profile_title);
        tap(R.string.logout);
        see(R.string.create_patient);
        tap(R.string.staff_entry);
        type(0,"data");
        type(1,"navigation-test");
        tap("Se connecter");
        see("Se déconnecter");
        find(TeamDesign.titles.get("deletions"));
        find(request);
        tap("Vérifier le compte de la demande");
        confirm();
        contains("Essai liaison · ••••••04");
        absent("00000004");
        back();
        back();
        tap("Se déconnecter");
        see(R.string.create_patient);
    }

    // Redirect only the system picker. CHIFAA still downloads and writes its own export.
    @androidx.annotation.RequiresApi(29)
    String saveExport(String suffix, String mime) throws Exception {
        android.content.ContentResolver files = activity.getContentResolver();
        android.content.ContentValues entry = new android.content.ContentValues();
        entry.put(android.provider.MediaStore.MediaColumns.DISPLAY_NAME,"chifaa-test-" + UUID.randomUUID() + "." + suffix);
        entry.put(android.provider.MediaStore.MediaColumns.MIME_TYPE,mime);
        android.net.Uri uri = files.insert(android.provider.MediaStore.Downloads.EXTERNAL_CONTENT_URI,entry);
        assertNotNull(uri);
        Instrumentation runner = InstrumentationRegistry.getInstrumentation();
        android.content.IntentFilter filter = new android.content.IntentFilter(android.content.Intent.ACTION_CREATE_DOCUMENT);
        filter.addCategory(android.content.Intent.CATEGORY_OPENABLE);
        filter.addDataType(mime);
        Instrumentation.ActivityResult choice = new Instrumentation.ActivityResult(Activity.RESULT_OK,
                new android.content.Intent().setData(uri));
        Instrumentation.ActivityMonitor monitor = runner.addMonitor(filter,choice,true);
        try {
            tap(R.string.export_data);
            await("fichier " + suffix,v -> v == activity.content && monitor.getHits() == 1 && activity.exporter == null);
            try (java.io.InputStream stream = files.openInputStream(uri)) {
                assertNotNull(stream);
                java.util.Scanner reader = new java.util.Scanner(stream,"UTF-8").useDelimiter("\\A");
                return reader.hasNext() ? reader.next() : "";
            }
        } finally {
            runner.removeMonitor(monitor);
            files.delete(uri,null,null);
        }
    }

    @Test public void companionGuidesAndUnknownTopic() {
        register(true,"00000009");
        tap(R.string.chat);
        tap(R.string.new_chat);
        see(R.string.companion_greeting);
        type("Question non reconnue");
        tap(R.string.send);
        see(R.string.fallback);
        type("Comment exporter mes données ?");
        tap(R.string.send);
        contains(s(R.string.export_data));
        tap(R.string.privacy);
        see(R.string.export_data);
    }

    @Test public void companionShowsSourceAndKeepsEditedRating() {
        register(true,"00000008");
        tap(R.string.chat);
        tap(R.string.new_chat);
        see(R.string.companion_greeting);
        absent(s(R.string.rate));
        see(R.string.write);
        type("Accompagnement fictif");
        tap(R.string.send);
        contains("Université");
        View star = await("note",v -> "Note 4 sur 5".equals(v.getContentDescription()));
        org.junit.Assert.assertTrue(star instanceof ImageButton);
        org.junit.Assert.assertNull(star.getBackground());
        press(star);
        await("note",v -> "Note 4 sur 5".equals(v.getContentDescription()) && v.isSelected());
        tap("Note 2 sur 5");
        await("note",v -> "Note 2 sur 5".equals(v.getContentDescription()) && v.isSelected());
        back();
        find("Accompagnement fictif");
        contains("Université");
        await("note",v -> "Note 2 sur 5".equals(v.getContentDescription()) && v.isSelected());
        tap("Ouvrir la fiche");
        see(R.string.source);
        back();
        see(R.string.reload);
        back();
        see(R.string.write);
        back();
        tap(R.string.new_chat);
        see(R.string.write);
        type("Bonjour");
        tap(R.string.send);
        contains("compagnon");
    }

    @Test public void portal() throws Exception {
        register(true);
        tap(R.string.space);
        tap(R.string.journey);
        see(R.string.save);
        back();
        tap(R.string.journey);
        tap(R.string.save);
        see(R.string.journey);
        tap(R.string.checkin);
        tap("Fatigue");
        tap(R.string.save);
        see(R.string.chart);
        contains("Fatigue");
        back();
        home();
        for (int destination : new int[]{R.string.library,R.string.directory}) {
            tap(destination);
            see(R.string.reload);
            absent(s(R.string.auth_missing));
            back();
            home();
        }
        tap(R.string.chat);
        tap(R.string.new_chat);
        see(R.string.write);
        type("Accompagnement fictif");
        tap(R.string.send);
        tap("Ouvrir la fiche");
        see(R.string.source);
        see("Accompagnement fictif");
        back();
        see(R.string.reload);
        back();
        see(R.string.write);
        back();
        tap(R.string.new_chat);
        see(R.string.write);
        type("TEST_DETRESSE");
        tap(R.string.send);
        see(R.string.rate);
        tap("Note 5 sur 5");
        await("note",v -> "Note 5 sur 5".equals(v.getContentDescription()) && v.isSelected());
        back();
        back();
        home();
        tap("Données");
        see(R.string.consents_title);
        tap(R.string.export_data);
        if (android.os.Build.VERSION.SDK_INT >= 29) {
            JSONObject exported = new JSONObject(saveExport("json", "application/json"));
            assertTrue(exported.length() > 0);
        }
        see("JSON");
        tap("CSV");
        if (android.os.Build.VERSION.SDK_INT >= 29) {
            String csv = saveExport("csv","text/csv");
            assertTrue(csv.startsWith("section,json\r\n"));
            assertTrue(csv.length() > "section,json".length());
        }
        back();
        tap(R.string.delete_account);
        tap(R.string.delete_account);
        confirm();
        contains("REQ-");
        tap(R.string.health_consent);
        tap(R.string.withdraw);
        confirm();
        see(R.string.consents_title);
        back();
        home();
        absent(s(R.string.space));
        tap(R.string.profile_title);
        tap(R.string.logout);
        see(R.string.create_patient);
    }
}
