package com.example.chifaa;

import android.view.*;
import android.widget.*;
import androidx.test.core.app.ActivityScenario;
import android.os.SystemClock;
import java.util.*;
import java.util.function.Predicate;
import org.junit.*;
import static org.junit.Assert.*;
import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.matcher.ViewMatchers.withText;
import static androidx.test.espresso.matcher.RootMatchers.isDialog;

abstract class UiTest {
    ActivityScenario<MainActivity> scenario;
    MainActivity activity;

    @Before public void start() {
        scenario = ActivityScenario.launch(MainActivity.class);
        scenario.onActivity(a -> activity = a);
    }

    @After public void stop() {
        if (scenario == null) return;
        if (sandbox()) scenario.onActivity(a -> a.exit());
        scenario.close();
    }

    boolean sandbox() {
        return BuildConfig.CHIFAA_API_URL.equals("http://10.0.2.2:18080/api/v1");
    }

    String s(int res,Object... args) { return activity.s(res,args); }
    void recreate() { scenario.recreate(); scenario.onActivity(a -> activity = a); }

    View search(View view, Predicate<View> match) {
        if (view.getVisibility() != View.VISIBLE) return null;
        if (match.test(view)) return view;
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup)view;
            for (int i = 0; i < group.getChildCount(); i++) {
                View found = search(group.getChildAt(i),match);
                if (found != null) return found;
            }
        }
        return null;
    }

    boolean has(View view, String text) {
        return text.equals(view.getContentDescription()) || view instanceof TextView &&
                (text.equals(((TextView)view).getText().toString()) || text.equals(((TextView)view).getHint()));
    }

    View await(String name, Predicate<View> condition) {
        View[] found = new View[1];
        long limit = SystemClock.elapsedRealtime()+16000;
        while (SystemClock.elapsedRealtime() < limit) {
            scenario.onActivity(a -> {
                if (!a.busy) found[0] = search(a.findViewById(android.R.id.content),condition);
            });
            if (found[0] != null) return found[0];
            SystemClock.sleep(100);
        }
        throw new AssertionError("Élément introuvable : "+ name);
    }

    void see(int res) { see(s(res)); }
    void see(String label) { await(label,v -> has(v,label)); }
    void contains(String text) { await(text,v -> v instanceof TextView && ((TextView)v).getText().toString().contains(text)); }
    void absent(String text) { scenario.onActivity(a -> assertNull(search(a.content,v -> has(v,text)))); }
    void tap(int res) { tap(s(res)); }
    void tap(String text) { press(await(text,v -> has(v,text) && v.isEnabled() && v.isClickable())); }

    void press(View target) {
        scenario.onActivity(a -> {
            target.requestRectangleOnScreen(new android.graphics.Rect(0,0,target.getWidth(),target.getHeight()),true);
            assertTrue(target.isEnabled());
            assertTrue(target.performClick() || target instanceof CompoundButton);
        });
    }

    void find(String text) {
        View match = await(text,v -> v instanceof TextView && ((TextView)v).getText().toString().contains(text));
        scenario.onActivity(a -> {
            View current = match;
            while (!current.isClickable() && current.getParent() instanceof View) current = (View) current.getParent();
            if (current.isClickable()) current.performClick();
        });
    }

    void enabled(int id, boolean expected) {
        View button = await(s(id), v -> has(v,s(id)) && v instanceof Button);
        scenario.onActivity(a -> assertEquals(expected,button.isEnabled()));
    }

    void type(String value) { type(0,value); }
    void type(int index,String value) {
        await("saisie",v -> v instanceof EditText && v.isEnabled());
        scenario.onActivity(a -> {
            int[] count = {0};
            EditText field = (EditText) search(a.content, v -> v instanceof EditText && v.isEnabled() && count[0]++ == index);
            assertNotNull(field);
            field.setText(value);
        });
    }

    void back() { scenario.onActivity(a -> a.getOnBackPressedDispatcher().onBackPressed()); }
    void choose(int label, String value) { tap(label); option(value); }
    void option(String value) { onView(withText(value)).inRoot(isDialog()).perform(click()); }
    void confirm() { option(s(R.string.confirm)); }
}
