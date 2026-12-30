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

final class Editor extends Screen {
    final Workspace workspace;
    final StaffGraph team;
    final JSONObject row;
    final String action;
    final Map<String,String> values = new LinkedHashMap<>();
    final Set<String> selected = new LinkedHashSet<>();
    CheckBox confirm;
    Button save;

    Editor(Workspace workspace, JSONObject row, String action) {
        super(workspace.a);
        this.workspace = workspace;
        this.team = workspace.team;
        this.row = row == null ? json() : row;
        this.action = action;
    }

    static String[] transitions(String status) {
        int pos = Arrays.asList(steps).indexOf(status);
        return pos < 0 ? new String[0] : Arrays.copyOfRange(steps,pos,Math.min(steps.length,pos+2));
    }

    String[] options(String field) {
        switch (field) {
            case "language": return langs;
            case "governorate": return regions;
            case "service_type": return categories;
            case "evidence_level": return new String[]{"High","Moderate","Low","Expert opinion"};
            case "local_applicability": return new String[]{"Applies","Needs adaptation","Not applicable"};
            case "cost": return new String[]{"Free","Covered by CNAM","Paid","Unknown"};
            case "verification_method": return methods;
            case "event_status": return transitions(value(row,field));
            case "action_taken": return new String[]{"Resource shared","Human contacted","Referral","None needed"};
            case "referral_outcome": return new String[]{"Contacted","Attended","Declined","Unknown","N/A"};
            case "delete_account": return new String[]{"no","yes"};
            case "reviewer_id": return workspace.reviewers.toArray(new String[0]);
            case "decision": return new String[]{"Suitable","Revise"};
            default: return null;
        }
    }

    Map<String,String> form() {
        switch (action) {
            case "evaluate": return pairs("decision","Mon avis");
            case "approve": return review;
            case "verify": return pairs("verification_method",service.get("verification_method"));
            case "update": return event;
            case "close": return closure;
            case "submit": case "retire": return Collections.emptyMap();
            default: return workspace.area.equals("knowledge") ? article : service;
        }
    }

    String initial(String key) {
        String current = value(row,key);
        switch (key) {
            case "reviewer_id": return team.id;
            case "language": return current.isEmpty() ? "French" : current;
            case "review_date": return PatientRepository.today();
            case "content_version": return action.equals("version") ? "" :
                    current.isEmpty() ? "1.0" : current.replaceFirst("^v","");
            case "languages": return "";
            default: return current;
        }
    }

    void show() {
        Runnable back = row.length() == 0 ? workspace::list : () -> workspace.detail(row);
        team.header(actions.get(action),row.length() == 0 ? titles.get(workspace.area) : workspace.title(row),
                workspace.area,back);
        a.link("Retour", back);
        if (action.equals("approve")) note("Relecteur · " + StaffGraph.staffLabel(team.id));
        if (action.equals("update")) a.text("Pour transférer une alerte, choisissez le référent qui prendra la suite.");
        if (action.equals("evaluate")) a.text("Votre avis porte sur la révision " +
                value(row,"content_version").replaceFirst("^v","") +
                ". Il est indépendant des notes des utilisatrices et de la publication.");
        form().forEach(this::field);
        confirm = a.check(root,"Cette suppression est irréversible. Je confirme la suppression du compte",false);
        confirm.setTextColor(0xffa31633);
        confirm.setOnCheckedChangeListener((button,on) -> validate());
        save = a.go("Confirmer",this::send);
        validate();
    }

    void field(String key, String label) {
        String initial = initial(key);
        values.put(key,initial);
        String[] keys = options(key);
        if (key.equals("languages")) {
            a.heading(label);
            for (String lang : langs) {
                if (value(row,key).contains(lang)) selected.add(lang);
                a.check(root,team.translate(lang),selected.contains(lang)).setOnCheckedChangeListener((view,checked) -> {
                    if (checked) selected.add(lang); else selected.remove(lang);
                    validate();
                });
            }
        } else if (keys != null) {
            String[] labels = Arrays.stream(keys).map(k -> key.equals("reviewer_id")
                    ? (k.equals(team.id) ? "Moi · " : "") + StaffGraph.staffLabel(k) : team.translate(k)).toArray(String[]::new);
            a.choice(root,label,keys,labels,initial, option -> {
                values.put(key,option);
                validate();
            });
        } else {
            a.title(root,label, R.dimen.secondary);
            EditText field = a.field(root,label,initial);
            if (key.equals("content_text")) {
                field.setSingleLine(false);
                field.setMinLines(4);
                field.setGravity(Gravity.TOP);
            }
            a.watch(field, () -> { values.put(key,input(field)); validate(); });
        }
    }

    boolean valid(String key) {
        String text = values.get(key).trim();
        switch (key) {
            case "languages": return !selected.isEmpty();
            case "content_version":
                String version = text.replaceFirst("^v","");
                return version.length() <= 9 && version.matches("[0-9]+[.][0-9]+");
            case "referral_outcome": return true;
            case "action_taken": return !text.isEmpty() || !Arrays.asList("Resolved","Closed").contains(values.get("event_status"));
            default: return !text.isEmpty();
        }
    }

    void validate() {
        boolean deleting = "yes".equals(values.get("delete_account"));
        confirm.setVisibility(deleting ? View.VISIBLE : View.GONE);
        if (!deleting && confirm.isChecked()) confirm.setChecked(false);
        save.setEnabled(values.keySet().stream().allMatch(this::valid) && (!deleting || confirm.isChecked()));
        save.setText(deleting ? "Supprimer définitivement" : action.equals("evaluate") ? "Enregistrer mon avis" : "Confirmer");
        save.setAlpha(save.isEnabled() ? 1 : .5f);
    }

    void send() {
        JSONObject body = json();
        try {
            for (String key : values.keySet()) {
                String field = values.get(key).trim();
                switch (key) {
                    case "languages": body.put(key,new JSONArray(selected)); break;
                    case "content_version": body.put(key,"v"+field.replaceFirst("^v","")); break;
                    case "delete_account": body.put(key,field.equals("yes")); break;
                    default: if (!field.isEmpty()) body.put(key,field);
                }
            }
        } catch (JSONException e) { a.notice(s(R.string.error_input)); return; }
        workspace.submit(row.length() == 0 ? null : row,action,body);
    }
}
