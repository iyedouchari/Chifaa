package com.example.chifaa;

import android.text.InputType;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.*;
import org.json.JSONObject;
import java.util.*;
import static com.example.chifaa.Json.json;

final class StaffAccounts extends Screen {
    private static final String[] ROLES = {"Admin","Content team","Clinical reviewer","Data steward","Safety reviewer"};
    private static final String[] LABELS = {"Administrateur","Équipe contenu","Relecteur clinique",
            "Responsable des données","Référent sécurité"};
    private final StaffGraph staff;
    private String query = "", role = "", status = "";
    private LinearLayout cards;
    private TextView count;

    StaffAccounts(StaffGraph staff) {
        super(staff.a);
        this.staff = staff;
    }

    void show() {
        a.heading("Comptes de l’équipe");
        int active = 0;
        for (JSONObject row : staff.accounts) if (row.optBoolean("active")) active++;
        LinearLayout summary = a.panel();
        a.title(summary, active + " actifs   ·   " + (staff.accounts.size()-active) + " inactifs", R.dimen.subheading);
        a.go("Ajouter un compte", () -> form(null));
        EditText search = a.field(root,"Rechercher un identifiant",query);
        a.choice(root,"Rôle",withAll(ROLES,""),withAll(LABELS,"Tous les rôles"),role,key -> {
            role = key;
            filter();
        });
        a.choice(root,"Statut",new String[]{"","active","inactive"},
                new String[]{"Tous les statuts","Actif","Inactif"},status,key -> {
                    status = key;
                    filter();
                });
        a.link("Actualiser", () -> staff.connect(null));
        a.link("Se déconnecter",a::logout);
        count = a.text("");
        cards = new LinearLayout(a.local);
        cards.setOrientation(LinearLayout.VERTICAL);
        root.addView(cards,-1,-2);
        a.watch(search, () -> {
            query = input(search);
            filter();
        });
        filter();
    }

    private String[] withAll(String[] items, String first) {
        String[] result = new String[items.length+1];
        result[0] = first;
        System.arraycopy(items,0,result,1,items.length);
        return result;
    }

    private void filter() {
        cards.removeAllViews();
        String term = query.toLowerCase(Locale.ROOT);
        for (JSONObject row : staff.accounts) {
            String username = row.optString("login");
            String code = row.optString("role");
            boolean active = row.optBoolean("active");
            if (!username.toLowerCase(Locale.ROOT).contains(term)) continue;
            if (!role.isEmpty() && !role.equals(code)) continue;
            if (!status.isEmpty() && active != status.equals("active")) continue;
            LinearLayout card = a.add(cards,R.layout.panel);
            a.title(card,username,R.dimen.subheading);
            int index = Arrays.asList(ROLES).indexOf(code);
            a.text(card,(index < 0 ? code : LABELS[index]) + " · " + (active ? "Actif" : "Inactif"));
            card.setOnClickListener(v -> form(row));
            a.action(card,"Modifier",false,() -> form(row));
        }
        int size = cards.getChildCount();
        count.setText(size == 0 ? "Aucun compte trouvé" : size + " / " + staff.accounts.size() + " comptes");
    }

    private void form(JSONObject row) {
        boolean create = row == null;
        String id = create ? "" : row.optString("staff_id");
        boolean self = !create && id.equals(staff.id);
        staff.header(create ? "Ajouter un compte" : "Modifier le compte",
                create ? "Espace équipe" : row.optString("login"),"admin",staff::home);
        a.back(staff::home);
        LinearLayout panel = a.panel();
        EditText login = a.field(panel,"Identifiant",create ? "" : row.optString("login"));
        login.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        String[] selected = {create ? "" : row.optString("role")};
        if (self) a.text(panel,"Administrateur · Votre compte");
        else a.choice(panel,"Rôle",ROLES,LABELS,selected[0],key -> selected[0] = key);
        CheckBox active = a.check(panel,"Compte actif",create || row.optBoolean("active"));
        active.setEnabled(!self);
        EditText password = secret(panel,create ? "Mot de passe" : "Nouveau mot de passe (facultatif)");
        EditText repeat = secret(panel,"Confirmer le mot de passe");
        a.text(panel,"12 caractères minimum." + (create ? "" : " Laissez les deux champs vides pour conserver le mot de passe."));
        a.go(create ? "Créer le compte" : "Enregistrer", () -> {
            String name = input(login), pass = password.getText().toString();
            if (name.isEmpty()) { login.setError("Identifiant obligatoire"); return; }
            if (selected[0].isEmpty()) { a.notice("Sélectionnez un rôle."); return; }
            if ((create || !pass.isEmpty()) && (pass.trim().length()<12 || pass.length()>256)) {
                password.setError("Saisissez entre 12 et 256 caractères.");
                return;
            }
            if (!pass.equals(repeat.getText().toString())) {
                repeat.setError("Les mots de passe sont différents.");
                return;
            }
            // JSONObject.put omits a null value, preserving the current password on ordinary edits.
            JSONObject request = json("login",name,"role",selected[0],"active",active.isChecked(),
                    "password",pass.isEmpty() ? null : pass);
            boolean reconnect = self && (!name.equals(row.optString("login")) || !pass.isEmpty());
            Runnable submit = () -> save(id,request,reconnect);
            if (reconnect) a.confirm("Enregistrer vos modifications et vous reconnecter ?",submit);
            else if (!create && !pass.isEmpty()) a.confirm("Réinitialiser le mot de passe et fermer les sessions de ce compte ?",submit);
            else if (!create && row.optBoolean("active") && !active.isChecked()) a.confirm("Désactiver ce compte ?",submit);
            else submit.run();
        });
    }

    private EditText secret(LinearLayout panel, String label) {
        EditText field = a.field(panel,label,"");
        field.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        field.setSaveEnabled(false);
        if (android.os.Build.VERSION.SDK_INT >= 26) field.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
        field.setImeOptions(EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING);
        return field;
    }

    private void save(String id, JSONObject body, boolean reconnect) {
        a.run(() -> id.isEmpty() ? post("/staff/accounts",body)
                : put("/staff/accounts/"+android.net.Uri.encode(id),body), saved -> {
            if (reconnect) { a.exit(); return; }
            List<JSONObject> updated = new ArrayList<>(staff.accounts);
            updated.removeIf(row -> id.equals(row.optString("staff_id")));
            updated.add(0,saved);
            staff.accounts = updated;
            query = role = status = "";
            staff.home();
            a.notice("Compte enregistré.");
        }, error -> {
            String code = error.getMessage();
            if ("CONFLICT".equals(code)) a.notice("Cet identifiant est déjà utilisé.");
            else if ("INVALID_REQUEST".equals(code)) a.notice("Vérifiez le rôle et l’identifiant (lettres, chiffres, . _ @ + -).");
            else if ("SELF_LOCKOUT".equals(code)) a.notice("Vous devez conserver votre accès administrateur.");
            else a.failure(error);
        });
    }
}
