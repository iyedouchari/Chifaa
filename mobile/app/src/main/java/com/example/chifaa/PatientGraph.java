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

final class PatientGraph extends Screen {
    static final String SERVICE = "Service use", HEALTH = "Health data", SURVEY = "Survey";
    static final String[] BANDS = {"18–29","30–39","40–49","50–59","60+"};
    final boolean registering;
    String phone = "", challenge = "", ticket = "", version = "";
    boolean health, survey, service;
    List<JSONObject> texts = new ArrayList<>();
    JSONObject profile = json();
    final Portal portal;

    PatientGraph(MainActivity a, boolean create) {
        super(a);
        portal = new Portal(this);
        registering = create;
        if (!a.token.isEmpty()) resume(a.token);
        else if (create) age();
        else phone();
    }

    private TextView warning;

    void failure(String code) {
        int message;
        switch (code) {
            case "NOT_FOUND": message = R.string.auth_missing; break;
            case "OTP_INVALID": message = R.string.error_code; break;
            case "OTP_COOLDOWN": message = R.string.error_cooldown; break;
            case "INVALID_REQUEST": message = R.string.error_input; break;
            case "TICKET_INVALID":
            case "ACCOUNT_ALREADY_EXISTS":
                ticket = "";
                phone();
                message = code.equals("TICKET_INVALID") ? R.string.error_session : R.string.already_registered;
                break;
            case "SERVICE_CONSENT_REQUIRED":
                if (a.token.isEmpty()) { message = R.string.error_consent; break; }
                profile = json();
                health = service = false;
                permissions(true);
                message = R.string.error_consent;
                break;
            case "HEALTH_CONSENT_REQUIRED":
                health = false;
                portal.home();
                message = R.string.health_consent;
                break;
            case "": message = R.string.error_connection; break;
            default: message = R.string.error_general;
        }
        if (warning != null) root.removeView(warning);
        warning = a.text(s(message));
        warning.setTextColor(0xffb82035);
        root.removeView(warning);
        root.addView(warning,0);
        a.scroll.scrollTo(0,0);
    }

    void header(Runnable previous) {
        a.page(previous);
        TextView logo = a.title(root, "  CHIFAA", R.dimen.logo_title);
        logo.setTextColor(a.accent);
        logo.setGravity(Gravity.CENTER_VERTICAL);
        logo.setCompoundDrawablesRelativeWithIntrinsicBounds(R.drawable.ic_brand, 0, 0, 0);
    }

    void age() {
        header(a::exit);
        note(s(R.string.care_notice));
        a.heading(s(R.string.welcome));
        a.heading(s(R.string.age_title));
        a.text(s(R.string.age_message));
        a.go(s(R.string.age_yes), () -> a.run(() -> get("/consents/texts"), result -> {
            loadTexts(result);
            permissions(false);
        }));
        a.link(s(R.string.age_no), () -> {
            header(a::exit);
            a.heading(s(R.string.minor_title));
            a.text(s(R.string.minor_message));
            a.link(s(R.string.back), a::exit);
        });
    }

    void loadTexts(JSONObject result) {
        version = result.optString("version");
        texts = rows(result.optJSONArray("texts"));
    }

    String terms(String purpose) {
        for (JSONObject item : texts)
            if (purpose.equals(item.optString("purpose"))) return item.optString(a.ar ? "ar" : "fr");
        return "";
    }

    Switch consent(String purpose, int label, int off, int on, boolean selected) {
        View view = a.add(root, R.layout.consent);
        boolean required = purpose.equals(SERVICE);
        TextView badge = view.findViewById(R.id.badge);
        badge.setText(required ? R.string.required_choice : R.string.optional_choice);
        badge.setTextColor(required ? 0xff952338 : 0xff15634d);
        badge.setBackground(a.round(required ? 0xffffe2e4 : 0xffddf4eb, 24));
        Switch toggle = view.findViewById(R.id.toggle);
        toggle.setText(s(label));
        TextView effect = view.findViewById(R.id.effect);
        TextView details = view.findViewById(R.id.details);
        details.setText(terms(purpose));
        Button terms = view.findViewById(R.id.terms);
        terms.setOnClickListener(v -> {
            boolean expand = details.getVisibility() == View.GONE;
            details.setVisibility(expand ? View.VISIBLE : View.GONE);
            terms.setText(s(expand ? R.string.hide_terms : R.string.read_terms));
        });
        GradientDrawable shape = a.round(Color.WHITE, 20);
        view.setBackground(shape);
        toggle.setChecked(!selected);
        CompoundButton.OnCheckedChangeListener update = (button, checked) -> {
            if (required) service = checked;
            else if (purpose.equals(HEALTH)) health = checked;
            else survey = checked;
            effect.setText(s(checked ? on : off));
            shape.setStroke(a.dp(1), checked ? a.accent : 0xffdac3cc);
            android.animation.ValueAnimator fade = android.animation.ValueAnimator.ofArgb(
                    checked ? Color.WHITE : 0xfffff0f5, checked ? 0xfffff0f5 : Color.WHITE);
            fade.addUpdateListener(anim -> shape.setColor((int) anim.getAnimatedValue()));
            fade.start();
        };
        toggle.setOnCheckedChangeListener(update);
        toggle.setChecked(selected);
        return toggle;
    }

    void permissions(boolean renew) {
        header(renew ? a::logout : this::age);
        a.heading(s(R.string.permission_heading));
        a.text(s(renew ? R.string.renew_service : R.string.permission_hint));
        Switch required = consent(SERVICE, R.string.service_consent,
                renew ? R.string.renew_block : R.string.registration_block,
                renew ? R.string.renew_done : R.string.signup_allowed, service);
        if (!renew) {
            consent(HEALTH, R.string.health_consent, R.string.health_off, R.string.health_on, health);
            consent(SURVEY, R.string.survey_consent, R.string.survey_off, R.string.survey_on, survey);
            a.go(s(R.string.accept_all), () -> {
                service = health = survey = true;
                phone();
            });
        }
        Button accept = a.link(s(renew ? R.string.accept : R.string.accept_choices), () -> {
            if (!renew) phone();
            else a.run(() -> put("/consents/Service%20use", json("given", true, "version", version)),
                    response -> resume(a.token));
        });
        accept.setEnabled(service);
        accept.setAlpha(service ? 1 : .5f);
        required.setOnClickListener(v -> {
            accept.setEnabled(service);
            accept.setAlpha(service ? 1 : .5f);
        });
        a.link(s(R.string.reject_service), a::logout);
    }

    static String digits(String text) {
        StringBuilder out = new StringBuilder();
        for (char c : text.toCharArray()) {
            int n = Character.digit(c, 10);
            out.append(n < 0 ? c : (char) ('0' + n));
        }
        return out.toString();
    }

    void phone() {
        Runnable previous = registering ? () -> permissions(false) : a::exit;
        header(previous);
        a.heading(s(registering ? R.string.create_patient : R.string.sign_in_patient));
        EditText number = a.field(root, s(R.string.phone), phone);
        number.setInputType(InputType.TYPE_CLASS_PHONE);
        number.setFilters(new InputFilter[]{new InputFilter.LengthFilter(40)});
        Button send = a.go(s(R.string.send_code), () -> {
            phone = digits(input(number));
            a.run(() -> post("/auth/otp/request", json("phone", phone, "age_confirmed_18plus", true))
                    .getString("challenge_id"), id -> {
                challenge = id;
                otp();
            });
        });
        Runnable validate = () -> send.setEnabled(!input(number).isEmpty());
        a.watch(number, validate);
        validate.run();
        a.link(s(R.string.back), previous);
    }

    void otp() {
        header(this::phone);
        a.heading(s(R.string.verify_title));
        a.text(s(R.string.verification_code_help));
        EditText code = a.field(root, s(R.string.code), "");
        code.setInputType(InputType.TYPE_CLASS_NUMBER);
        code.setFilters(new InputFilter[]{new InputFilter.LengthFilter(6)});
        Button verify = a.go(s(R.string.verify), () -> {
            JSONObject body = json("challenge_id", challenge, "code", digits(input(code)));
            a.run(() -> post("/auth/otp/verify", body), result -> {
                boolean existing = "authenticated".equals(result.optString("status"));
                if (existing == registering) {
                    if (existing) a.revoke(result.optString("access_token"), false);
                    header(this::phone);
                    a.heading(s(registering ? R.string.create_patient : R.string.sign_in_patient));
                    a.text(s(existing ? R.string.already_registered : R.string.no_account));
                    a.go(s(R.string.back_home_screen), a::exit);
                    a.link(s(R.string.back), this::phone);
                } else if (existing) resume(result.optString("access_token"));
                else {
                    ticket = result.optString("registration_ticket");
                    edit(false);
                }
            });
        });
        verify.setEnabled(false);
        a.watch(code, () -> verify.setEnabled(digits(input(code)).matches("[0-9]{6}")));
        a.link(s(R.string.back), this::phone);
    }

    static boolean granted(List<JSONObject> records, String purpose, String version) {
        for (JSONObject row : records)
            if (purpose.equals(row.optString("consent_purpose")) && "Given".equals(row.optString("consent_status"))
                    && version.equals(row.optString("consent_version"))) return true;
        return false;
    }

    private static final class Account {
        final JSONObject permissions, profile;
        final List<JSONObject> records;

        Account(JSONObject permissions, List<JSONObject> records, JSONObject profile) {
            this.permissions = permissions;
            this.records = records;
            this.profile = profile;
        }
    }

    void resume(String access) {
        a.page(a::logout);
        a.run(() -> {
            JSONObject permissions = get("/consents/texts");
            String current = permissions.getString("version");
            List<JSONObject> records = rows(a.api.request("/consents", "GET", null, access).getJSONArray("consents"));
            JSONObject me = granted(records, SERVICE, current)
                    ? a.api.request("/users/me", "GET", null, access) : null;
            return new Account(permissions,records,me);
        }, result -> {
            loadTexts(result.permissions);
            health = granted(result.records, HEALTH, version);
            survey = granted(result.records, SURVEY, version);
            profile = result.profile;
            try { a.authenticate("patient", access); }
            catch (Exception invalid) { a.exit(); return; }
            if (profile == null) {
                profile = json();
                service = false;
                permissions(true);
            } else home();
        }, error -> {
            if (error instanceof ChifaaApi.ApiFailure && Arrays.asList("AUTH_REQUIRED","ACCOUNT_UNAVAILABLE").contains(error.getMessage())) {
                a.exit();
                return;
            }
            a.text(s(R.string.session_check_error));
            a.go(s(R.string.retry), () -> resume(access));
            a.link(s(R.string.back_home_screen), () -> {
                if (a.token.isEmpty()) a.revoke(access, false);
                a.logout();
            });
        });
    }

    void home() {
        a.locale(profile.optString("preferred_language"));
        portal.home();
    }

    void language() {
        JSONObject body = json("age_band", profile.optString("age_band"), "governorate", profile.optString("governorate"),
                "preferred_language", a.ar ? "French" : "MSA");
        a.run(() -> put("/users/me", body), result -> { profile = result; home(); });
    }

    void edit(boolean editing) {
        Runnable cancel = editing ? portal::profile : a::exit;
        header(editing ? cancel : this::phone);
        JSONObject initial = editing ? profile : json();
        EditText name = a.field(root, s(R.string.display_name), value(initial, "display_name"));
        name.setFilters(new InputFilter[]{new InputFilter.LengthFilter(64)});
        a.heading(s(R.string.profile_title));
        String[] values = {initial.optString("age_band"), initial.optString("governorate"),
                Arrays.asList("MSA","Darija").contains(initial.optString("preferred_language")) ? "MSA" : "French"};
        a.choice(root, s(R.string.age_band), BANDS, BANDS, values[0], v -> values[0] = v);
        a.choice(root, s(R.string.governorate), regions, array(R.array.governorate_labels), values[1], v -> values[1] = v);
        String[] labels = array(R.array.language_labels);
        a.choice(root, s(R.string.language), new String[]{"French","MSA"}, new String[]{labels[1], labels[2]},
                values[2], v -> values[2] = v);
        a.go(s(R.string.save), () -> {
            if (!Arrays.asList(BANDS).contains(values[0]) || !Arrays.asList(regions).contains(values[1])) {
                a.notice(s(R.string.error_input));
                return;
            }
            JSONObject data = json("age_band", values[0], "governorate", values[1],
                    "preferred_language", values[2], "display_name", input(name));
            if (editing) a.run(() -> put("/users/me", data), result -> { profile = result; home(); });
            else {
                JSONObject body = json("age_confirmed_18plus", true, "registration_ticket", ticket,
                        "consent_version", version, "consents", json("service", true, "health", health, "survey", survey),
                        "profile", data);
                a.run(() -> post("/auth/register", body).getString("access_token"), access -> {
                    ticket = "";
                    resume(access);
                });
            }
        });
        a.link(s(R.string.cancel), cancel);
    }
}
