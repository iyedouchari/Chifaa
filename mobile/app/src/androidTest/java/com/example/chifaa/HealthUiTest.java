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

public class HealthUiTest extends UiTest {
    private void show(JSONObject data) {
        scenario.onActivity(a -> {
            a.patient = new PatientGraph(a,false);
            a.patient.health = true;
            new HealthSpace(a.patient.portal).show(data);
        });
    }

    @Test public void historyAndDatedEntry() {
        show(json("catalogue",json("effects",new JSONArray(),"phases",new JSONArray()),
                "history",new JSONArray().put(json("date","2024-03-05","effects",new JSONArray())),"profile",json()));
        see("Aucun effet enregistré (sélection vide).");
        tap("Voir le détail");
        option(activity.getString(android.R.string.ok));
        tap(R.string.checkin);
        type("2024-02-30");
        enabled(R.string.save,false);
        type("2024-02-29");
        enabled(R.string.save,true);
    }

    @Test public void inspectActualEffectsAndMissingData() {
        JSONArray catalogue = new JSONArray().put(json("code","A","fr","Effet A")).put(json("code","B","fr","Effet B"));
        JSONArray history = new JSONArray().put(json("date","2024-04-08","effects",new JSONArray().put("A").put("B")))
                .put(json("date","2024-04-09","effects",JSONObject.NULL));
        show(json("catalogue",json("effects",catalogue),"history",history,"profile",json("treatments",new JSONArray())));
        see("2 effets");
        see("N/D");
        see("Données sur les effets indisponibles.");
        see("Effet A · Effet B");
        tap(s(R.string.fertility_section));
        tap("Oui");
        enabled(R.string.save,true);
    }
}
