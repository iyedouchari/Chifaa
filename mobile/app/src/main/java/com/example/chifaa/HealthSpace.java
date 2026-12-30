package com.example.chifaa;

import android.app.*;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.os.*;
import android.view.*;
import android.widget.*;
import android.text.*;
import com.example.chifaa.data.*;
import org.json.*;
import java.util.*;
import static com.example.chifaa.data.PatientRepository.rows;
import static com.example.chifaa.Json.*;

final class HealthSpace extends Screen {
    static final String DECLINE = "Prefer not to say";
    final Portal portal;
    JSONObject data, profile;
    int tab = 2;

    HealthSpace(Portal portal) { super(portal.a); this.portal = portal; }

    void load() {
        tab = 2;
        a.run(() -> get("/health-space"), this::show);
    }

    void show(JSONObject response) {
        data = response;
        profile = data.optJSONObject("profile");
        if (profile == null) profile = json();
        page(tab);
    }

    void page(int index) {
        tab = index;
        section(index != 2 ? () -> page(2) : portal::home, s(R.string.space));
        portal.tabs(1);
        LinearLayout tabs = chips(root);
        chip(tabs,s(R.string.history),index == 2, () -> page(2));
        chip(tabs,s(R.string.journey),index == 0, () -> page(0));
        chip(tabs,s(R.string.fertility_section),index == 3, () -> page(3));
        switch (tab) {
            case 0: journey(); break;
            case 1: checkin(); break;
            case 2:
                new HealthHistory(a).show(data.optJSONArray("history"), options("effects"));
                Button add = a.go("+ " + s(R.string.checkin), () -> page(1));
                add.setContentDescription(s(R.string.checkin));
                a.font(add, R.dimen.body);
                add.setTypeface(Typeface.DEFAULT_BOLD);
                add.setMinHeight(a.px(R.dimen.touch_min));
                add.setMinimumHeight(a.px(R.dimen.touch_min));
                LinearLayout warning = surface(root);
                warning.setElevation(0);
                warning.setBackground(a.round(PINK,14));
                caption(warning,s(R.string.care_notice),false).setTextColor(MainActivity.INK);
                break;
            case 3: fertility(); break;
        }
    }

    Map<String,String> options(String key) {
        Map<String,String> labels = new LinkedHashMap<>();
        JSONObject catalogue = data.optJSONObject("catalogue");
        if (catalogue != null) for (JSONObject row : rows(catalogue.optJSONArray(key))) {
            if (!row.isNull("code") && !value(row,"fr").trim().isEmpty())
                labels.put(row.optString("code"), row.optString(a.ar ? "ar" : "fr",row.optString("fr")));
        }
        return labels;
    }

    void save(JSONObject body, boolean checkin) {
        a.run(() -> checkin ? post("/health-space/checkins",body) : put("/health-space/profile",body),
                response -> {
                    tab = 2;
                    show(response);
                    a.notice(s(R.string.saved));
                });
    }

    void fertility() {
        String key = "fertility_info_interest";
        String previous = value(profile, key);
        a.title(root,s(R.string.fertility), R.dimen.section_title);
        String[] answers = array(R.array.options);
        RadioGroup group = new RadioGroup(a.local);
        root.addView(group);
        String[] codes = {"true","false",""};
        for (int i = 0; i < codes.length; i++) {
            RadioButton radio = new RadioButton(a.local);
            radio.setId(View.generateViewId());
            radio.setTag(codes[i]);
            radio.setMinHeight(a.px(R.dimen.touch_min));
            radio.setText(i < 2 ? answers[i] : s(R.string.skip));
            group.addView(radio);
            if (codes[i].equals(previous)) radio.setChecked(true);
        }
        Button save = a.go(s(R.string.save), () -> {
            String choice = (String) group.findViewById(group.getCheckedRadioButtonId()).getTag();
            JSONObject copy = copyProfile();
            set(copy,key,choice.isEmpty() ? JSONObject.NULL : Boolean.valueOf(choice));
            if (copy.isNull("treatments")) set(copy,"treatments",new JSONArray());
            save(copy,false);
        });
        save.setEnabled(false);
        Button articles = a.link(s(R.string.fertility_articles),
                () -> portal.sheet(s(R.string.fertility_search), () -> page(3)));
        articles.setVisibility(previous.equals("true") ? View.VISIBLE : View.GONE);
        group.setOnCheckedChangeListener((view,id) -> {
            String choice = (String) group.findViewById(id).getTag();
            save.setEnabled(!previous.equals(choice));
            articles.setVisibility(previous.equals("true") && choice.equals(previous) ? View.VISIBLE : View.GONE);
        });
    }

    JSONObject copyProfile() {
        try { return new JSONObject(profile.toString()); }
        catch (JSONException e) { throw new IllegalStateException(e); }
    }

    static void set(JSONObject data, String key, Object value) {
        try { data.put(key,value); }
        catch (JSONException e) { throw new IllegalArgumentException(e); }
    }

    void multiple(Map<String,String> options, Set<String> selected) {
        Map<String,CheckBox> checks = new LinkedHashMap<>();
        options.forEach((code,label) -> {
            CheckBox box = a.check(root,label,selected.contains(code));
            checks.put(code,box);
            box.setOnCheckedChangeListener((button, checked) -> {
                if (checked) {
                    if (code.equals(DECLINE)) {
                        selected.clear();
                        checks.forEach((other,view) -> { if (!code.equals(other)) view.setChecked(false); });
                    } else if (checks.containsKey(DECLINE)) checks.get(DECLINE).setChecked(false);
                    selected.add(code);
                } else selected.remove(code);
                button.setBackground(a.round(checked ? MainActivity.BLUSH : Color.TRANSPARENT, 18));
            });
        });
    }

    void field(JSONObject body, String key, int caption, String[] codes, String[] names, boolean decline) {
        List<String> keys = new ArrayList<>(Arrays.asList(codes)), labels = new ArrayList<>(Arrays.asList(names));
        keys.add(decline ? DECLINE : "");
        labels.add(s(R.string.skip));
        a.choice(root, s(caption), keys.toArray(new String[0]), labels.toArray(new String[0]),
                body.isNull(key) ? keys.get(keys.size()-1) : body.optString(key), choice -> {
                    if (choice.isEmpty()) body.remove(key); else set(body,key,choice);
                });
    }

    void journey() {
        JSONObject body = copyProfile();
        field(body,"cancer_type",R.string.cancer,new String[]{"Breast","Cervical","Other"},array(R.array.cancers),true);
        Map<String,String> phases = options("phases");
        if (phases.isEmpty()) a.text(s(R.string.phase) + " · " + s(R.string.missing));
        else field(body,"care_phase",R.string.phase,phases.keySet().toArray(new String[0]),
                phases.values().toArray(new String[0]),false);
        field(body,"diagnosis_period_band",R.string.period,new String[]{"<1 yr","1–2 yrs","3–5 yrs",">5 yrs"},
                array(R.array.periods),false);
        a.text(s(R.string.year));
        EditText year = a.field(root,s(R.string.skip),value(profile,"diagnosis_year"));
        year.setInputType(InputType.TYPE_CLASS_NUMBER);
        year.setFilters(new InputFilter[]{new InputFilter.LengthFilter(4)});
        a.title(root,s(R.string.treatments), R.dimen.subheading);
        String[] codes = {"Surgery","Reconstruction","Chemotherapy","Radiotherapy","Hormone therapy",
                "Targeted therapy","Immunotherapy",DECLINE};
        String[] names = array(R.array.therapies);
        Map<String,String> therapies = new LinkedHashMap<>();
        for (int i = 0; i < codes.length; i++) therapies.put(codes[i],i < names.length ? names[i] : s(R.string.skip));
        Set<String> selected = new LinkedHashSet<>();
        JSONArray old = profile.optJSONArray("treatments");
        if (old != null) for (int i = 0; i < old.length(); i++) selected.add(old.optString(i));
        multiple(therapies,selected);
        field(body,"facility_type",R.string.facility,new String[]{"Public hospital","Private clinic","Abroad"},
                array(R.array.facilities),true);
        Button save = a.go(s(R.string.save), () -> {
            String y = PatientGraph.digits(input(year));
            set(body,"diagnosis_year",y.isEmpty() ? JSONObject.NULL : Integer.parseInt(y));
            set(body,"treatments",new JSONArray(selected));
            save(body,false);
        });
        a.watch(year, () -> {
            String y = PatientGraph.digits(input(year));
            boolean valid = y.isEmpty() || (y.matches("[0-9]{4}") && Integer.parseInt(y) >= 1950
                    && Integer.parseInt(y) <= Calendar.getInstance().get(Calendar.YEAR));
            save.setEnabled(valid);
            year.setError(valid ? null : s(R.string.error_input));
        });
    }

    static boolean validDay(String date) {
        return PatientRepository.valid(date) && date.compareTo(PatientRepository.today()) <= 0;
    }

    void checkin() {
        a.heading(s(R.string.checkin));
        a.text(s(R.string.date_label));
        EditText day = a.field(root,s(R.string.date_label),PatientRepository.today());
        a.title(root,s(R.string.effects), R.dimen.subheading);
        Map<String,String> options = options("effects");
        Set<String> effects = new LinkedHashSet<>();
        if (options.isEmpty()) a.text("La liste des effets est indisponible. Si vous enregistrez ce bilan, seule la date sera renseignée.");
        multiple(options,effects);
        Button save = a.go(s(R.string.save), () -> save(json("date", input(day), "effects", new JSONArray(effects)),true));
        a.watch(day, () -> {
            boolean valid = validDay(input(day));
            day.setError(valid ? null : s(R.string.error_input));
            save.setEnabled(valid);
        });
    }
}
