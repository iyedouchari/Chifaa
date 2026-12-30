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

final class Workspace extends Screen {
    final StaffGraph team;
    final String area, path, key;
    final List<String> reviewers = new ArrayList<>();
    List<JSONObject> items = Collections.emptyList();
    final Map<String,String> fields = new LinkedHashMap<>();
    boolean priority;
    String query = "", filter = "";
    LinearLayout results;

    Workspace(StaffGraph team, String area) {
        super(team.a);
        this.team = team;
        this.area = area;
        path = "/staff/" + area;
        key = ids.get(area);
        for (Map<String,String> group : Arrays.asList(article,review,service,event,closure)) fields.putAll(group);
        fields.putAll(pairs("approval_status","État","clinical_reviewer","Relecteur","flagged_at","Signalement",
                "trigger_type","Déclencheur","severity","Gravité","resolved_at","Résolution",
                "received_at","Réception","closed_at","Clôture","handled_by","Responsable"));
    }

    void load() {
        if (!rights.get(a.area).contains(area)) return;
        team.header(titles.get(area),roles.get(a.area),area,team::home);
        a.link("Retour",team::home);
        a.link("Actualiser",this::load);
        a.run(() -> {
            List<String> names = new ArrayList<>();
            if (area.equals("safety")) for (JSONObject row : rows(get(path+"/reviewers").getJSONArray("items")))
                names.add(row.getString("staff_id"));
            List<JSONObject> loaded = rows(get(path).getJSONArray("items"));
            return (Runnable) () -> {
                reviewers.clear();
                reviewers.addAll(names);
                items = loaded;
                list();
            };
        }, Runnable::run, this::failure);
    }

    void failure(Exception error) {
        String code = error instanceof ChifaaApi.ApiFailure ? error.getMessage() : "";
        switch (code) {
            case "AUTH_REQUIRED": case "STAFF_AUTH_REQUIRED": case "STAFF_REQUIRED": a.exit(); break;
            case "NOT_FOUND": a.notice("Élément indisponible. Actualisez la liste."); break;
            case "FORBIDDEN": a.notice("Cette opération ne vous est pas autorisée."); break;
            case "INVALID_STATE": case "CONFLICT": a.notice("État incompatible. Actualisez la liste."); break;
            case "": a.notice("Connexion impossible. Actualisez la liste."); break;
            default: a.notice("Vérifiez les champs, la révision et les dates.");
        }
    }

    String category(JSONObject row) {
        switch (area) {
            case "reviews": return row.isNull("decision") ? "Pending" : value(row,"decision");
            case "deletions": return row.isNull("closed_at") ? "En attente" : "Clôturée";
            case "knowledge": return "review".equals(value(row,"queue")) ? "À relire" : value(row,"approval_status");
            case "directory": return value(row,"service_type");
            default: return value(row,"severity");
        }
    }

    String title(JSONObject row) {
        switch (area) {
            case "knowledge": case "reviews":
                String name = value(row,"title") + " · " + value(row,"content_version").replaceFirst("^v","");
                return area.equals("knowledge") ? name + " · " + team.translate(category(row)) : name;
            case "directory": return value(row,"org_name") + " · " + team.translate(value(row,"governorate"));
            case "safety": return team.translate(category(row)) + " · " + team.translate(value(row,"event_status"))
                    + " · " + first(value(row,"flagged_at"),16).replace('T',' ');
            default: return value(row,key) + " · " + category(row);
        }
    }

    boolean pending(JSONObject row) {
        switch (area) {
            case "knowledge": return a.area.equals("clinical") ? "review".equals(value(row,"queue"))
                    : "Draft".equals(category(row));
            case "reviews": return row.isNull("decision");
            case "directory": return row.optBoolean("overdue");
            case "safety": return row.isNull("reviewer_id") && !value(row,"event_status").equals("Closed");
            default: return row.isNull("closed_at");
        }
    }

    void list() {
        team.header(titles.get(area),roles.get(a.area),area,team::home);
        a.link("Retour",team::home);
        if (a.area.equals("content") && (area.equals("knowledge") || area.equals("directory")))
            a.go(area.equals("knowledge") ? "Créer un brouillon" : "Ajouter un service", () -> edit(null,"create"));
        String label;
        switch (area) {
            case "knowledge": label = a.area.equals("clinical") ? "À relire" : "Brouillons à préparer"; break;
            case "reviews": label = "À évaluer"; break;
            case "directory": label = "À vérifier"; break;
            case "safety": label = "Sans référent"; break;
            default: label = "À traiter";
        }
        a.link("Actualiser",this::load);
        CheckBox urgent = a.check(root,label + " · " + items.stream().filter(this::pending).count(),priority);
        EditText search = a.field(root,"Rechercher",query);
        Set<String> codes = new LinkedHashSet<>();
        codes.add("");
        for (JSONObject row : items) codes.add(category(row));
        if (!codes.contains(filter)) filter = "";
        String[] options = codes.toArray(new String[0]);
        String[] names = codes.stream().map(k -> k.isEmpty() ? "Tous" : team.translate(k)).toArray(String[]::new);
        a.choice(root,"Filtrer",options,names,filter,k -> { filter = k; render(); });
        a.link("Effacer les filtres", () -> { reset(); list(); });
        results = a.add(root,R.layout.line);
        results.setOrientation(LinearLayout.VERTICAL);
        urgent.setOnCheckedChangeListener((button,checked) -> { priority = checked; render(); });
        a.watch(search, () -> { query = input(search); render(); });
        render();
    }

    void reset() { priority = false; filter = query = ""; }

    void render() {
        results.removeAllViews();
        TextView count = a.text(results,"");
        int n = 0;
        for (JSONObject row : items) {
            if (priority && !pending(row) || !filter.isEmpty() && !category(row).equals(filter)) continue;
            String visible = title(row) + " " + category(row) + " " + row.toString();
            if (!visible.toLowerCase(Locale.ROOT).contains(query.toLowerCase(Locale.ROOT))) continue;
            n++;
            LinearLayout card = a.add(results,R.layout.panel);
            a.title(card,title(row), R.dimen.card_title);
            boolean urgent = category(row).equals("Critical") || row.optBoolean("overdue");
            a.text(card,team.translate(category(row))).setTextColor(urgent ? 0xffaa2544 : a.accent);
            switch (area) {
                case "reviews": a.text(card,row.optInt("uses") + " envois · " + row.optInt("rating_count") + " avis"); break;
                case "deletions": a.text(card,"Reçue le " + date(value(row,"received_at"))); break;
                case "safety": a.text(card,row.isNull("reviewer_id") ? "Sans référent" : StaffGraph.staffLabel(value(row,"reviewer_id"))); break;
            }
            if (row.optBoolean("overdue")) a.text(card,"Vérification en retard").setTextColor(0xffaa2544);
            card.setOnClickListener(v -> detail(row));
        }
        count.setText(n == 0 ? items.isEmpty() ? "La file est vide." : "Aucun résultat" : n + " résultat" + (n > 1 ? "s" : ""));
    }

    static List<String> editorialActions(String role, JSONObject row) {
        boolean approved = "Clinically approved".equals(row.optString("approval_status"));
        boolean draft = "Draft".equals(row.optString("approval_status"));
        boolean queued = "review".equals(row.optString("queue"));
        if (role.equals("clinical") && draft && queued) return Arrays.asList("approve");
        if (role.equals("clinical") && approved) return Arrays.asList("retire");
        if (role.equals("content") && draft && !queued) return Arrays.asList("edit","submit");
        if (role.equals("content") && approved && row.isNull("superseded_by") && !row.optBoolean("has_revision"))
            return Arrays.asList("version");
        return Collections.emptyList();
    }

    static List<JSONObject> history(List<JSONObject> rows, JSONObject selected) {
        Set<String> chain = new HashSet<>();
        chain.add(selected.optString("content_id"));
        boolean changed;
        do {
            int old = chain.size();
            for (JSONObject row : rows) {
                String item = value(row,"content_id"), parent = value(row,"previous_id");
                if (!parent.isEmpty() && (chain.contains(item) || chain.contains(parent))) {
                    chain.add(item);
                    chain.add(parent);
                }
            }
            changed = old != chain.size();
        } while (changed);
        List<JSONObject> versions = new ArrayList<>();
        for (JSONObject row : rows) if (chain.contains(value(row,"content_id"))) versions.add(row);
        return versions;
    }

    List<String> allowed(JSONObject row) {
        switch (area) {
            case "reviews": return Arrays.asList("evaluate");
            case "knowledge": return editorialActions(a.area,row);
            case "directory": return Arrays.asList("edit","verify");
            case "safety":
                if (!value(row,"event_status").equals("Closed") && Arrays.asList("",team.id).contains(value(row,"reviewer_id")))
                    return Arrays.asList("update");
                break;
            case "deletions": if (row.isNull("closed_at")) return Arrays.asList("close");
        }
        return Collections.emptyList();
    }

    String display(JSONObject row, String key) {
        String text = value(row,key);
        if (key.equals("languages")) {
            List<String> names = new ArrayList<>();
            JSONArray codes = row.optJSONArray(key);
            if (codes != null) for (int i=0; i<codes.length(); i++) names.add(team.translate(codes.optString(i)));
            return String.join(", ",names);
        }
        if (key.equals("content_version")) return text.replaceFirst("^v","");
        if (Arrays.asList("clinical_reviewer","reviewer_id","handled_by").contains(key)) return StaffGraph.staffLabel(text);
        if (key.equals("trigger_type") && text.toLowerCase(Locale.ROOT).startsWith("test ")) return "Exercice de signalement";
        return team.translate(text);
    }

    void detail(JSONObject row) {
        team.header(titles.get(area),title(row),area,this::list);
        a.link("Retour",this::list);
        if (row.optBoolean("overdue")) note("Vérification en retard · plus de 12 mois");
        LinearLayout panel = a.panel();
        if (!area.equals("reviews")) fields.forEach((key,label) -> {
            if (!row.isNull(key)) detail(panel,label,display(row,key));
        });
        if (area.equals("knowledge") || area.equals("reviews")) {
            if (area.equals("reviews")) {
                a.heading(team.translate(category(row)));
                detail(panel,"Réponse pédagogique",(row.optBoolean("is_fictional") ?
                        "Support pédagogique · sans validation médicale\n" : "") + value(row,"title") + "\n" + value(row,"content_text"));
                detail(panel,"Source",value(row,"source_reference"));
                if (!row.isNull("reviewed_at")) detail(panel,"Mon dernier avis",date(value(row,"reviewed_at")));
            }
            if (a.area.equals("clinical")) {
                int n = row.optInt("rating_count");
                detail(panel,"Avis des utilisatrices",n == 0 ? "Aucun avis" : value(row,"rating_mean")+"/5 · "+n+" avis");
            }
            if (area.equals("knowledge")) {
                a.title(root,"Historique des révisions", R.dimen.subheading);
                for (JSONObject version : history(items,row)) a.link(title(version),() -> detail(version));
            }
        }
        if (area.equals("safety") && !row.isNull("resolution_seconds")) {
            long sec = row.optLong("resolution_seconds");
            detail(panel,"Délai de résolution",sec/3600 + " h " + sec/60%60 + " min " + sec%60 + " s");
        }
        if (area.equals("deletions") && row.isNull("closed_at")) audit(row);
        for (String action : allowed(row)) a.go(actions.get(action),() -> edit(row,action));
    }

    String path(JSONObject row) { return row == null ? path : path + "/" + row.optString(key); }

    void audit(JSONObject row) {
        LinearLayout records = a.panel();
        a.link("Consulter les consentements", () -> a.run(() -> get(path(row)+"/consents").getJSONArray("items"), result -> {
            records.removeAllViews();
            if (result.length() == 0) a.text(records,"Aucun consentement enregistré.");
            for (JSONObject item : rows(result)) {
                detail(records,"Référence du texte · " + value(item,"consent_version").replaceFirst("^v",""),
                        purpose.get(value(item,"consent_purpose")) + " · " + status.get(value(item,"consent_status")) +
                                " · " + first(value(item,"decided_at"),10));
            }
        },this::failure));
        TextView identity = a.text("");
        a.link("Vérifier le compte de la demande", () -> a.confirm("Vérification avant suppression\nCet accès est journalisé. Le pseudonyme et les deux derniers chiffres du téléphone permettent de vérifier la demande.",
                () -> a.run(() -> post(path(row)+"/identity",json("purpose","Verify deletion request")),
                        data -> identity.setText(data.optString("display_name","—")+" · ••••••"+value(data,"phone_suffix")),this::failure)));
    }

    void edit(JSONObject row, String action) {
        if (row != null && !allowed(row).contains(action)) return;
        new Editor(this,row,action).show();
    }

    void submit(JSONObject row, String action, JSONObject body) {
        a.run(() -> post(path(row)+"/"+action,body), response -> {
            reset();
            items = Collections.emptyList();
            a.notice("Modification enregistrée.");
            load();
        }, this::failure);
    }
}
