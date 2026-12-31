package com.example.chifaa;

import org.json.*;
import com.example.chifaa.data.PatientRepository;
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

public class StaffTest extends UiTest {
    void saved() {
        tap("Confirmer");
        see("Actualiser");
    }

    @Test public void administratorHomeOnlyShowsAccounts() {
        Assume.assumeTrue(sandbox());
        scenario.onActivity(a -> {
            a.area = "admin";
            a.staff = new StaffGraph(a);
            a.staff.accounts = Arrays.asList(json("login","équipe-démo","role","Support","active",true));
            a.staff.home();
        });
        see("Comptes de l’équipe");
        see("équipe-démo");
        see("Support · Actif");
        assertTrue(TeamDesign.rights.get("admin").isEmpty());
        for (String title : TeamDesign.titles.values()) absent(title+"    ›");
    }

    void signIn(String role) {
        Assume.assumeTrue(sandbox());
        tap(R.string.staff_entry);
        type(0,role);
        type(1,"navigation-test");
        tap("Se connecter");
        see("Se déconnecter");
    }

    void field(String name, String value) {
        EditText target = (EditText) await(name,v -> v instanceof EditText && has(v,name));
        scenario.onActivity(a -> target.setText(value));
    }

    @Test public void newArticleRevisionAndDirectoryEntry() {
        signIn("content");
        find(TeamDesign.titles.get("knowledge"));
        tap("Créer un brouillon");
        Map<String,String> article = TeamDesign.article;
        field(article.get("title"),"Séance fictive de navigation");
        field(article.get("topic"),"Information");
        field(article.get("content_text"),"Exercice de navigation sur données fictives.");
        field(article.get("source_type"),"Test");
        field(article.get("source_reference"),"Atelier de démonstration");
        tap(article.get("evidence_level"));
        option(TeamDesign.translations.get("Low"));
        tap(article.get("local_applicability"));
        option(TeamDesign.translations.get("Applies"));
        field(article.get("expiry_date"),"2098-12-31");
        saved();
        contains("Séance fictive de navigation");

        find("Accompagnement fictif");
        tap(TeamDesign.actions.get("version"));
        field(article.get("content_version"),"1.1");
        saved();
        contains("Accompagnement fictif · 1.1");
        tap("Retour");

        find(TeamDesign.titles.get("directory"));
        tap("Ajouter un service");
        Map<String,String> service = TeamDesign.service;
        field(service.get("org_name"),"Annuaire fictif de navigation");
        tap(service.get("governorate"));
        option("Tunis");
        tap(service.get("service_type"));
        option(activity.array(R.array.public_categories)[0]);
        field(service.get("address"),"Adresse fictive");
        field(service.get("contact_phone"),"00000003");
        tap("Français");
        tap(service.get("cost"));
        option(TeamDesign.translations.get("Free"));
        field(service.get("verified_date"),PatientRepository.today());
        tap(service.get("verification_method"));
        option(TeamDesign.translations.get(TeamDesign.methods[0]));
        saved();
        contains("Annuaire fictif de navigation");
        tap("Retour");
        tap("Se déconnecter");
        see(R.string.create_patient);
    }

    @Test public void administrationFromIsolatedApi() {
        Assume.assumeTrue(sandbox() && "true".equals(
                InstrumentationRegistry.getArguments().getString("adminFixture")));
        tap(R.string.staff_entry);
        type(0,"admin");
        type(1,"navigation-test");
        tap("Se connecter");
        see("Comptes de l’équipe");
        for (String role : Arrays.asList("content","clinical","safety","data","admin")) see(role);
        scenario.onActivity(a -> {
            assertEquals("admin",a.area);
            assertTrue(TeamDesign.rights.get(a.area).isEmpty());
        });
        recreate();
        see("Comptes de l’équipe");
        tap("Se déconnecter");
        see(R.string.create_patient);
    }

    @Test public void adminManagesAccounts() {
        Assume.assumeTrue(sandbox());
        signIn("admin");
        see("5 actifs   ·   0 inactifs");
        tap("Ajouter un compte");
        type(0,"agent.demo");
        tap("Rôle");
        option("Équipe contenu");
        type(1,"Exemple-local-2026");
        type(2,"Exemple-local-2026");
        tap("Créer le compte");
        see("agent.demo");
        see("6 actifs   ·   0 inactifs");
        type("agent.demo");
        see("1 / 6 comptes");
        tap("Modifier");
        type(0,"agent.test");
        tap("Rôle");
        option("Relecteur clinique");
        tap("Compte actif");
        tap("Enregistrer");
        confirm();
        see("5 actifs   ·   1 inactifs");
        tap("Statut");
        option("Inactif");
        see("agent.test");
        absent("admin");
        tap("Rôle");
        option("Relecteur clinique");
        see("1 / 6 comptes");
        tap("Modifier");
        tap("Compte actif");
        type(1,"Remplacement-test-2026");
        type(2,"Remplacement-test-2026");
        tap("Enregistrer");
        confirm();
        see("6 actifs   ·   0 inactifs");
        tap("Actualiser");
        see("agent.test");
        tap("Se déconnecter");
        see(R.string.create_patient);
    }

    @Test public void fourRoles() {
        Assume.assumeTrue(sandbox());
        for (String role : Arrays.asList("content","clinical","safety","data")) {
            List<String> areas = TeamDesign.rights.get(role);
            signIn(role);
            if (role.equals("content")) {
                recreate();
                see("Se déconnecter");
            }
            for (String key : TeamDesign.titles.keySet())
                if (!areas.contains(key)) absent(TeamDesign.titles.get(key)+"    ›");
            for (String area : areas) {
                find(TeamDesign.titles.get(area));
                tap("Actualiser");
                switch (area) {
                    case "knowledge":
                        find("Atelier fictif");
                        if (role.equals("content")) {
                            tap("Modifier");
                            saved();
                            find("Atelier fictif");
                            tap("Soumettre à la relecture");
                            saved();
                            find("À relire");
                        } else {
                            tap("Approuver");
                            saved();
                            find("Atelier fictif · 1.0 · Approuvé");
                            tap("Retirer");
                            saved();
                            find("Retiré");
                        }
                        tap("Retour");
                        break;
                    case "reviews":
                        find("Accompagnement fictif");
                        tap("Évaluer la réponse");
                        tap("Mon avis");
                        option("À réviser");
                        tap("Enregistrer mon avis");
                        find("À réviser");
                        tap("Retour");
                        break;
                    case "directory":
                        find("Vérification en retard");
                        tap("Modifier");
                        saved();
                        find("Relais fictif");
                        tap("Vérifier");
                        saved();
                        absent("Vérification en retard");
                        break;
                    case "safety":
                        find("Critique");
                        tap("Attribuer et mettre à jour");
                        tap("Ouverte");
                        option("En cours");
                        saved();
                        find("En cours");
                        tap("Retour");
                        break;
                    case "deletions":
                        find("En attente");
                        tap("Consulter les consentements");
                        contains("Service ·");
                        tap("Traiter la demande");
                        type("Essai isolé");
                        tap(TeamDesign.closure.get("delete_account"));
                        option("Supprimer définitivement le compte");
                        press(await("confirmation",v -> v instanceof CheckBox));
                        tap("Supprimer définitivement");
                        find("Clôturée");
                        tap("Retour");
                        break;
                }
                tap("Retour");
            }
            tap("Se déconnecter");
            see(R.string.create_patient);
        }
    }
}
