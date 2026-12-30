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

import static com.example.chifaa.TeamDesign.*;

final class StaffGraph extends Screen {
    String id = "";
    List<JSONObject> accounts = Collections.emptyList();
    final Map<String,String> dictionary = new HashMap<>(translations);

    StaffGraph(MainActivity a) {
        super(a);
        a.locale("French");
        localize(regions,R.array.governorate_labels);
        localize(categories,R.array.public_categories);
        login();
        if (!a.token.isEmpty()) connect(null);
    }

    void localize(String[] codes, int res) {
        String[] labels = array(res);
        for (int i = 0; i < Math.min(codes.length,labels.length); i++) dictionary.put(codes[i],labels[i]);
    }

    static String staffLabel(String id) {
        return id.replaceFirst("(?i)^(?:DEMO|TEST)-([A-Z0-9]+)$","Équipe · $1");
    }

    String translate(String code) { return dictionary.getOrDefault(code, code); }

    int color(String key) {
        switch (key) {
            case "data": case "deletions": case "directory": return 0xff116862;
            case "clinical": case "reviews": return 0xff504998;
            case "safety": return 0xff954417;
            default: return 0xff971749;
        }
    }

    void header(String title, String subtitle, String section, Runnable previous) {
        a.page(previous);
        a.accent = color(section);
        LinearLayout panel = a.panel();
        panel.setBackground(a.round(a.accent, 22));
        a.title(panel, "CHIFAA   /   ÉQUIPE", R.dimen.chart_label).setTextColor(Color.WHITE);
        a.title(panel,title, R.dimen.page_title).setTextColor(Color.WHITE);
        a.text(panel,subtitle).setTextColor(Color.WHITE);
    }

    void login() {
        header("Espace équipe","Connexion professionnelle","",a::exit);
        if (a.token.isEmpty()) {
            View form = a.add(root,R.layout.staff_login);
            EditText login = form.findViewById(R.id.login), pass = form.findViewById(R.id.password);
            Button submit = form.findViewById(R.id.connect);
            a.button(submit,true,() -> {
                JSONObject credentials = json("login",input(login),"password",pass.getText().toString());
                pass.setText("");
                connect(credentials);
            });
            Runnable validate = () -> submit.setEnabled(!input(login).isEmpty() && pass.length() > 0);
            a.watch(login,validate);
            a.watch(pass,validate);
            validate.run();
        } else a.go("Réessayer", () -> connect(null));
        a.link("Retour à l’accueil",a::exit);
    }

    void connect(JSONObject credentials) {
        a.run(() -> {
            String section = a.area, token = a.token;
            if (credentials != null) {
                JSONObject session = a.api.request("/staff/login","POST",credentials,null);
                section = session.getString("section");
                token = session.getString("access_token");
            }
            if (!rights.containsKey(section)) throw new ChifaaApi.ApiFailure("FORBIDDEN");
            JSONObject info = a.api.request("/staff/sections/" + section,"GET",null,token);
            if (!section.equals(info.getString("section"))) throw new ChifaaApi.ApiFailure("FORBIDDEN");
            return new Object[]{new SessionStore.Session(section,token),info};
        }, result -> {
            SessionStore.Session session = (SessionStore.Session) result[0];
            JSONObject info = (JSONObject) result[1];
            try { a.authenticate(session.area,session.token); }
            catch (Exception error) { a.exit(); return; }
            accounts = rows(info.optJSONArray("accounts"));
            id = info.optString("staff_id");
            home();
        }, error -> {
            if (error instanceof ChifaaApi.ApiFailure) {
                if (credentials == null) a.exit();
                else a.notice("Identifiant ou mot de passe incorrect.");
            } else a.notice("Connexion impossible. Vérifiez le réseau.");
        });
    }

    void home() {
        header(roles.get(a.area), "Espace équipe   ·   " + staffLabel(id),a.area,a::logout);
        if (a.area.equals("admin")) {
            a.heading("Comptes de l’équipe");
            for (JSONObject account : accounts) {
                LinearLayout box = a.panel();
                a.title(box,account.optString("login"), R.dimen.subheading);
                a.text(box,account.optString("role") + " · " + (account.optBoolean("active") ? "Actif" : "Inactif"));
            }
        } else a.heading("Mes outils");
        for (String key : rights.get(a.area)) {
            LinearLayout box = a.panel();
            TextView name = a.title(box,titles.get(key) + "    ›", R.dimen.section_title);
            name.setTextColor(color(key));
            int icon;
            switch (key) {
                case "knowledge": icon = R.drawable.ic_library; break;
                case "directory": icon = R.drawable.ic_directory; break;
                case "safety": icon = R.drawable.ic_heart; break;
                case "reviews": icon = R.drawable.ic_chat; break;
                default: icon = R.drawable.ic_privacy;
            }
            android.graphics.drawable.Drawable symbol = a.local.getDrawable(icon).mutate();
            symbol.setTint(color(key));
            name.setCompoundDrawablesRelativeWithIntrinsicBounds(symbol,null,null,null);
            name.setCompoundDrawablePadding(a.px(R.dimen.control_padding));
            a.text(box, key.equals("knowledge") && a.area.equals("clinical") ?
                    "Relire les sources, approuver ou retirer les fiches." : descriptions.get(key));
            box.setOnClickListener(v -> new Workspace(this,key).load());
        }
        a.link("Se déconnecter",a::logout);
    }
}
