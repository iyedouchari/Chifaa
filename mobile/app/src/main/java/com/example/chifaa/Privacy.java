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

final class Privacy extends Screen {
    final PatientGraph patient;
    List<JSONObject> records = Collections.emptyList();
    String receipt = "", format = "JSON";
    byte[] payload;
    Privacy(PatientGraph patient) { super(patient.a); this.patient = patient; }

    void open() {
        start(patient.portal::home, s(R.string.privacy));
        patient.portal.tabs(4);
        a.run(() -> get("/consents").getJSONArray("consents"), items -> {
            records = rows(items);
            list();
        }, error -> {
            a.failure(error);
            if (a.patient != null) a.link(s(R.string.retry), this::open);
        });
    }

    void list() {
        start(patient.portal::home, s(R.string.privacy));
        patient.portal.tabs(4);
        a.title(root, s(R.string.consents_title), R.dimen.section_title);
        String[] purposes = {PatientGraph.SERVICE,PatientGraph.HEALTH,PatientGraph.SURVEY};
        int[] titles = {R.string.service_consent,R.string.health_consent,R.string.survey_consent};
        if (records.isEmpty()) a.link(s(R.string.retry), this::open);
        for (int i = 0; i < purposes.length; i++) {
            String purpose = purposes[i], title = s(titles[i]);
            boolean active = PatientGraph.granted(records, purpose, patient.version);
            LinearLayout panel = a.panel();
            a.title(panel, title, R.dimen.subheading).setOnClickListener(v -> review(purpose, title, active));
            for (JSONObject row : records) {
                if (purpose.equals(row.optString("consent_purpose"))) {
                    a.text(panel, s(active ? R.string.status_given : R.string.status_declined)
                            + " · " + date(row.optString("decided_at")));
                    break;
                }
            }
            a.action(panel, s(active ? R.string.withdraw : R.string.restore), false,
                    () -> review(purpose, title, active));
        }
        a.go(s(R.string.export_data), this::export);
        a.link(s(R.string.delete_account), this::delete).setEnabled(receipt.isEmpty());
        if (!receipt.isEmpty()) note(s(R.string.request_sent) + " · " + receipt);
    }

    void review(String purpose, String title, boolean active) {
        start(this::list, title);
        for (JSONObject row : records) {
            if (!purpose.equals(row.optString("consent_purpose"))) continue;
            int status;
            switch (row.optString("consent_status")) {
                case "Given": status = active ? R.string.status_given : R.string.status_expired; break;
                case "Withdrawn": status = R.string.status_withdrawn; break;
                case "Declined": status = R.string.status_declined; break;
                default: status = R.string.status_expired;
            }
            String stamp = value(row, "withdrawn_at");
            a.text(s(status) + " · " + date(stamp.isEmpty() ? row.optString("decided_at") : stamp));
            break;
        }
        a.text(patient.terms(purpose));
        if (active && purpose.equals(PatientGraph.SERVICE)) note(s(R.string.warning_service));
        if (active && purpose.equals(PatientGraph.HEALTH)) note(s(R.string.warning_health));
        String action = s(active ? R.string.withdraw : R.string.restore);
        a.go(action, () -> a.confirm(action + " · " + title, () ->
            a.run(() -> put("/consents/" + purpose.replace(" ", "%20"),
                    json("given", !active, "version", patient.version)).getJSONArray("consents"), result -> {
                records = rows(result);
                if (purpose.equals(PatientGraph.SERVICE) && active) { a.logout(); return; }
                if (purpose.equals(PatientGraph.HEALTH)) {
                    patient.health = !active;
                    if (!patient.health) patient.portal.clearHealth();
                }
                if (purpose.equals(PatientGraph.SURVEY)) patient.survey = !active;
                list();
            })));
        a.link(s(R.string.cancel), this::list);
    }

    void delete() {
        start(this::list, s(R.string.delete_account));
        a.go(s(R.string.delete_account), () -> a.confirm(s(R.string.delete_account), () ->
            a.run(() -> post("/me/deletion", json("record_type","Deletion request")).getString("request_id"),
                    id -> { receipt = id; list(); })));
        a.link(s(R.string.cancel), this::list);
    }

    static String exportText(JSONObject data, String format) throws JSONException {
        if ("JSON".equals(format)) return data.toString(2);
        List<String> fields = new ArrayList<>();
        fields.add("section,json");
        Iterator<String> keys = data.keys();
        while (keys.hasNext()) {
            String name = keys.next();
            String row = new JSONArray().put(data.get(name)).toString();
            fields.add("\"" + name.replace("\"","\"\"") + "\",\"" +
                    row.substring(1,row.length()-1).replace("\"","\"\"") + "\"");
        }
        return String.join("\r\n",fields);
    }

    void export() {
        start(this::list, s(R.string.export_data));
        a.title(root, s(R.string.export_format), R.dimen.secondary);
        RadioGroup formats = new RadioGroup(a.local);
        formats.setOrientation(LinearLayout.HORIZONTAL);
        root.addView(formats, ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        for (String name : new String[]{"JSON","CSV"}) {
            RadioButton option = new RadioButton(a.local);
            option.setId(View.generateViewId());
            option.setText(name);
            option.setMinHeight(a.px(R.dimen.touch_min));
            a.font(option, R.dimen.body);
            formats.addView(option, new RadioGroup.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
            if (name.equals(format)) formats.check(option.getId());
            option.setOnClickListener(v -> format = name);
        }
        a.go(s(R.string.export_data), () -> saveExport(format));
    }

    private void saveExport(String format) {
        a.run(() -> exportText(get("/me/export"), format), text -> {
            payload = text.getBytes(java.nio.charset.StandardCharsets.UTF_8);
            a.exporter = this;
            Intent picker = new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
                    .setType(format.equals("JSON") ? "application/json" : "text/csv")
                    .putExtra(Intent.EXTRA_TITLE, "chifaa." + format.toLowerCase(Locale.ROOT));
            try { a.startActivityForResult(picker, 71); }
            catch (ActivityNotFoundException missing) {
                payload = null;
                a.exporter = null;
                a.notice(s(R.string.error_general));
            }
        });
    }

    void write(android.net.Uri destination) {
        byte[] data = payload;
        payload = null;
        a.exporter = null;
        if (data == null) return;
        a.run(() -> {
            try (java.io.OutputStream file = a.getContentResolver().openOutputStream(destination, "wt")) {
                if (file == null) throw new java.io.IOException();
                file.write(data);
            }
            return true;
        }, done -> a.notice(s(R.string.export_done)));
    }
}
