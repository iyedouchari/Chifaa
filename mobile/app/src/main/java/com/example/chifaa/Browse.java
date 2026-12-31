package com.example.chifaa;

import android.app.*;
import android.content.*;
import android.graphics.*;
import android.os.*;
import android.view.*;
import android.widget.*;
import android.text.*;
import com.example.chifaa.data.*;
import org.json.*;
import java.util.*;
import static com.example.chifaa.data.PatientRepository.rows;
import static com.example.chifaa.Json.*;

final class Browse extends Screen {
    final Portal portal;
    final boolean library;
    final String path;
    static final String[] TYPES = {"Oncology","Psychological","Legal","Fertility","Financial","Peers",
            "Prosthetics and wigs","Transport","CNAM support"};
    static final String[] COSTS = {"Free","Covered by CNAM","Paid","Unknown"};
    String query = "", category = "", region = "";
    PatientRepository.Listing listing;
    LinearLayout results;

    Browse(Portal portal, boolean library) {
        super(portal.a);
        this.portal = portal;
        this.library = library;
        path = library ? "/library" : "/directory";
    }

    static List<String> words(String text) {
        String normal = java.text.Normalizer.normalize(text, java.text.Normalizer.Form.NFD)
                .replaceAll("\\p{M}+", "").toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{N}]+", " ").trim();
        return normal.isEmpty() ? Collections.emptyList() : Arrays.asList(normal.split(" "));
    }

    static boolean matches(JSONObject row, boolean library, List<String> terms, String type, String place) {
        String fields = library ? row.optString("title") : row.optString("org_name") + " "
                + row.optString("address").split("\nhttps://",2)[0] + " " + row.optString("contact_phone");
        List<String> tokens = words(fields + " " + type + " " + place);
        for (String word : terms) {
            boolean hit = false;
            for (String candidate : tokens) if (candidate.startsWith(word)) { hit = true; break; }
            if (!hit) return false;
        }
        return true;
    }

    void open() { open("", portal::home); }

    void open(String query, Runnable back) { open(query, "", back); }

    void open(String query, String initialCategory, Runnable back) {
        this.query = query;
        category = initialCategory;
        region = "";
        load(back);
    }

    void load(Runnable back) {
        section(back, s(library ? R.string.library : R.string.directory));
        portal.tabs(library ? 2 : 3);
        a.run(() -> a.repository.list(path, a.token), result -> {
            listing = result;
            for (JSONObject item : listing.items) {
                if (library && item.optString("content_id").equals(query)) {
                    this.query = "";
                    detail(item, back);
                    return;
                }
            }
            list(back);
        }, error -> {
            a.failure(error);
            if (a.patient != null && !(error instanceof ChifaaApi.ApiFailure))
            {
                a.reconnect(() -> load(back));
                a.go(s(R.string.retry), () -> load(back));
            }
        });
    }

    void list(Runnable back) {
        section(back, s(library ? R.string.library : R.string.directory));
        portal.tabs(library ? 2 : 3);
        a.reconnect(() -> load(back));
        if (listing.offline) note(s(R.string.offline_info));
        View form = a.add(root, R.layout.search);
        EditText search = form.findViewById(R.id.query);
        search.setPadding(a.px(R.dimen.control_padding),0,a.px(R.dimen.control_padding),0);
        search.setMinHeight(a.px(R.dimen.input_height));
        a.font(search, R.dimen.body);
        search.setHintTextColor(MUTED);
        search.setHint(library ? tr("Rechercher une fiche…","ابحثي عن بطاقة…") : s(R.string.governorate));
        search.setText(query);
        results = form.findViewById(R.id.results);
        LinearLayout filters = form.findViewById(R.id.filters);
        filters.setPadding(0,a.px(R.dimen.filter_gap),0,0);
        Set<String> topics = new LinkedHashSet<>();
        for (JSONObject item : listing.items) topics.add(item.optString(library ? "topic" : "service_type"));
        if (!category.isEmpty() && !topics.contains(category)) {
            if (!library && Arrays.asList(TYPES).contains(category)) topics.add(category);
            else category = "";
        }
        LinearLayout row = chips(filters);
        chip(row,s(R.string.all_items),category.isEmpty(), () -> {
            category = "";
            list(back);
        });
        for (String key : topics) {
            if (key.isEmpty()) continue;
            String name = library ? key : label(key,TYPES,R.array.public_categories);
            chip(row,name,key.equals(category), () -> {
                category = key;
                list(back);
            });
        }
        String[] codes = library ? new String[]{"French","MSA"} : regions;
        String[] languages = array(R.array.language_labels);
        String[] names = library ? new String[]{languages[1],languages[2]} : array(R.array.governorate_labels);
        int filterLabel = library ? R.string.language : R.string.governorate;
        Button filter = a.action(row,s(filterLabel) + " ▾",false, () -> {
            String[] choices = new String[names.length+1];
            choices[0] = s(R.string.all_items);
            System.arraycopy(names,0,choices,1,names.length);
            new AlertDialog.Builder(a).setTitle(s(filterLabel)).setItems(choices,(dialog,index) -> {
                region = index == 0 ? "" : codes[index-1];
                list(back);
            }).show();
        });
        filter.setLayoutParams(new LinearLayout.LayoutParams(-2,-2));
        a.font(filter, R.dimen.secondary);
        filter.setMinimumHeight(a.px(R.dimen.touch_min));
        filter.setMinHeight(a.px(R.dimen.touch_min));
        if (!region.isEmpty()) {
            String selected = names[Arrays.asList(codes).indexOf(region)];
            filter.setText(selected + " ▾");
            if (!library) search.setHint(s(filterLabel) + " : " + selected);
        }
        a.link(s(R.string.reload), () -> load(back));
        a.watch(search, () -> {
            query = search.getText().toString();
            show(back);
        });
        show(back);
    }

    String category(JSONObject item) {
        return library ? item.optString("topic") : label(item.optString("service_type"), TYPES, R.array.public_categories);
    }

    String place(JSONObject item) {
        return library ? label(item.optString("language"), languages, R.array.language_labels)
                : label(item.optString("governorate"), regions, R.array.governorate_labels);
    }

    void show(Runnable back) {
        results.removeAllViews();
        List<String> terms = words(query);
        boolean fictional = false;
        for (JSONObject row : listing.items) {
            if (!category.isEmpty() && !category.equals(row.optString(library ? "topic" : "service_type"))) continue;
            if (!region.isEmpty() && !region.equals(row.optString(library ? "language" : "governorate"))) continue;
            if (!matches(row, library, terms, category(row), place(row))) continue;
            if (library && row.optBoolean("is_fictional") && !fictional) {
                a.text(results, s(R.string.fiction)).setTextColor(a.accent);
                fictional = true;
            }
            LinearLayout body = iconCard(results, library ? R.drawable.ic_library : R.drawable.ic_directory);
            View card = (View) body.getParent();
            caption(body, row.optString(library ? "title" : "org_name"),true);
            if (library) {
                caption(body,category(row) + " · " + place(row) + " · " + tr("Revue le ","مراجعة ") +
                        date(row.optString("review_date")),false);
            } else {
                caption(body,category(row) + " · " + label(row.optString("cost"), COSTS, R.array.prices),false);
                caption(body,value(row,"address").split("\nhttps://",2)[0],false);
                caption(body,spokenLanguages(row),false);
                String phone = value(row,"contact_phone");
                if (!phone.isEmpty()) caption(body,phone,false);
                caption(body,tr("Vérifié le ","تم التحقق في ") + date(row.optString("verified_date")),false);
            }
            card.setOnClickListener(v -> detail(row, back));
            if (!library) call(row);
        }
        if (results.getChildCount() == 0) a.text(results, s(R.string.empty));
    }

    void detail(JSONObject item, Runnable previous) {
        Runnable back = () -> list(previous);
        start(back, "");
        portal.tabs(library ? 2 : 3);
        a.link(s(R.string.all_items), back);
        if (item.optBoolean("is_fictional")) note(s(R.string.fiction));
        a.heading(item.optString(library ? "title" : "org_name"));
        a.text(category(item) + " · " + place(item));
        if (library) {
            a.io.execute(() -> {
                try { a.repository.viewed(item); }
                catch (Exception failed) { a.runOnUiThread(() -> a.notice(s(R.string.error_general))); }
            });
            a.text(item.optString("content_text")).setTextIsSelectable(true);
            detail(root, s(R.string.source), item.optString("source_type") + " · " + item.optString("source_reference"));
            detail(root, s(R.string.evidence), label(item.optString("evidence_level"),
                    new String[]{"High","Moderate","Low","Expert opinion"}, R.array.proof));
            detail(root, s(R.string.review), item.optString("review_date"));
            return;
        }
        String[] parts = value(item, "address").split("\nhttps://",2);
        detail(root, s(R.string.address), parts[0]);
        if (parts.length == 2) {
            android.net.Uri uri = android.net.Uri.parse("https://" + parts[1]);
            if (uri.getHost() != null) a.link(s(R.string.source) + " · " + uri.getHost(),
                    () -> external(new Intent(Intent.ACTION_VIEW, uri)));
        }
        a.text(spokenLanguages(item));
        detail(root, s(R.string.cost), label(item.optString("cost"), COSTS, R.array.prices));
        detail(root, s(R.string.checked), date(item.optString("verified_date")));
        call(item);
    }

    String spokenLanguages(JSONObject item) {
        JSONArray langs = item.optJSONArray("languages");
        List<String> labels = new ArrayList<>();
        if (langs != null) for (int i = 0; i < langs.length(); i++)
            labels.add(label(langs.optString(i), languages, R.array.language_labels));
        return String.join(", ", labels);
    }

    void call(JSONObject item) {
        String phone = value(item, "contact_phone").replace(" ", "");
        if (item.optBoolean("phone_validated") && phone.matches("[+]?[0-9]{8,15}"))
            a.link(s(R.string.dial), () -> external(new Intent(Intent.ACTION_DIAL,
                    android.net.Uri.fromParts("tel", phone, null))));
        else a.text(s(R.string.no_call));
    }

    void external(Intent intent) {
        try { a.startActivity(intent); }
        catch (ActivityNotFoundException unavailable) { a.notice(s(R.string.no_call)); }
    }
}
