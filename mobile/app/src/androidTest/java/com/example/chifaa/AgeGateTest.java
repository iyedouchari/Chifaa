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

public class AgeGateTest extends UiTest {
    @Test public void backFromBothLogins() {
        tap(R.string.sign_in_patient);
        absent(s(R.string.age_confirmation));
        enabled(R.string.send_code,false);
        type("00000001");
        enabled(R.string.send_code,true);
        back();
        tap(R.string.staff_entry);
        see("Se connecter");
        back();
        see("Bienvenue sur CHIFAA");
    }

    @Test public void frenchOnly() {
        see("Bienvenue sur CHIFAA");
        absent("Français");
    }

    @Test public void minorCannotContinueToPhoneScreen() {
        tap(R.string.create_patient);
        tap(R.string.age_no);
        see(R.string.minor_title);
        absent(s(R.string.phone));
    }
}
