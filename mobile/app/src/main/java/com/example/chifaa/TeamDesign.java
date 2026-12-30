package com.example.chifaa;

import java.util.*;

final class TeamDesign {
    static Map<String,String> pairs(String... entries) {
        Map<String,String> result = new LinkedHashMap<>();
        for (int i = 0; i < entries.length; i += 2) result.put(entries[i], entries[i+1]);
        return Collections.unmodifiableMap(result);
    }

    static final Map<String,String> roles = pairs(
            "admin", "Administrateur",
            "content", "Équipe contenu",
            "clinical", "Relecteur clinique",
            "data", "Responsable des données",
            "safety", "Référent sécurité");

    static final Map<String,String> titles = pairs(
            "reviews", "Réponses du compagnon",
            "knowledge", "Bibliothèque",
            "directory", "Annuaire",
            "deletions", "Suppressions et consentements",
            "safety", "Alertes de sécurité");

    static final Map<String,String> ids = pairs(
            "reviews", "content_id",
            "knowledge", "content_id",
            "directory", "org_id",
            "deletions", "request_id",
            "safety", "event_id");

    static final Map<String,String> actions = pairs(
            "evaluate", "Évaluer la réponse",
            "edit", "Modifier",
            "version", "Nouvelle révision",
            "approve", "Approuver",
            "retire", "Retirer",
            "close", "Traiter la demande",
            "update", "Attribuer et mettre à jour",
            "verify", "Vérifier",
            "submit", "Soumettre à la relecture",
            "create", "Ajouter");

    static final Map<String,String> translations = pairs(
            "Suitable", "Adaptée",
            "Revise", "À réviser",
            "Pending", "À évaluer",
            "Draft", "Brouillon",
            "Clinically approved", "Approuvé",
            "Retired", "Retiré",
            "Critical", "Critique",
            "High", "Élevé",
            "Medium", "Moyen",
            "Low", "Faible",
            "Moderate", "Modéré",
            "Expert opinion", "Avis expert",
            "Open", "Ouverte",
            "In progress", "En cours",
            "Resolved", "Résolue",
            "Closed", "Clôturée",
            "Resource shared", "Ressource partagée",
            "Human contacted", "Personne contactée",
            "Referral", "Orientation",
            "None needed", "Aucune action requise",
            "Contacted", "Contact établi",
            "Attended", "Rendez-vous honoré",
            "Declined", "Refusé",
            "Unknown", "Inconnu",
            "N/A", "Sans objet",
            "French", "Français",
            "MSA", "Arabe standard",
            "Darija", "Darija",
            "Phone call", "Appel",
            "Site visit", "Visite",
            "Partner confirmation", "Confirmation partenaire",
            "Applies", "Applicable",
            "Needs adaptation", "À adapter",
            "Not applicable", "Non applicable",
            "Free", "Gratuit",
            "Covered by CNAM", "Pris en charge par la CNAM",
            "Paid", "Payant",
            "yes", "Supprimer définitivement le compte",
            "no", "Clôturer sans suppression");

    static final Map<String,String> descriptions = pairs(
            "knowledge", "Préparer les fiches, citer les sources et suivre les révisions.",
            "directory", "Mettre à jour les services et vérifier les coordonnées.",
            "reviews", "Évaluer les réponses pédagogiques du compagnon.",
            "deletions", "Vérifier les consentements et clôturer les demandes de suppression.",
            "safety", "Attribuer les alertes par gravité et suivre leur résolution.");

    static final Map<String,String> article = pairs(
            "title", "Titre",
            "topic", "Thème",
            "content_text", "Contenu",
            "language", "Langue",
            "source_type", "Type de source",
            "source_reference", "Référence",
            "evidence_level", "Niveau de preuve",
            "local_applicability", "Applicabilité locale",
            "content_version", "Révision (1.0)",
            "expiry_date", "Expiration (AAAA-MM-JJ)");

    static final Map<String,String> review = pairs(
            "review_date", "Relecture (AAAA-MM-JJ)",
            "expiry_date", "Expiration (AAAA-MM-JJ)");

    static final Map<String,String> service = pairs(
            "org_name", "Nom du service",
            "governorate", "Gouvernorat",
            "service_type", "Catégorie",
            "address", "Adresse",
            "contact_phone", "Téléphone",
            "languages", "Langues",
            "cost", "Coût",
            "verified_date", "Vérification (AAAA-MM-JJ)",
            "verification_method", "Méthode de vérification");

    static final Map<String,String> event = pairs(
            "reviewer_id", "Identifiant du référent",
            "event_status", "Statut",
            "action_taken", "Action réalisée",
            "referral_outcome", "Suite de l’orientation");

    static final Map<String,String> closure = pairs(
            "outcome", "Décision motivée sans données personnelles",
            "delete_account", "Traitement");

    static final Map<String,String> purpose = pairs(
            "Service use", "Service",
            "Health data", "Santé",
            "Survey", "Enquête");

    static final Map<String,String> status = pairs(
            "Given", "Accordé",
            "Declined", "Refusé",
            "Withdrawn", "Retiré",
            "Expired", "Expiré");
    static final String[] methods = {"Phone call","Site visit","Partner confirmation"};
    static final String[] categories = {"Oncology","Psychological","Legal","Fertility","Financial","Peers","Prosthetics and wigs","Transport","CNAM support"};
    static final String[] langs = {"French","Darija","MSA"};
    static final String[] steps = {"Open","In progress","Resolved","Closed"};
    static final Map<String,List<String>> rights = new LinkedHashMap<>();
    static {
        rights.put("admin", Arrays.asList());
        rights.put("clinical", Arrays.asList("knowledge","reviews"));
        rights.put("content", Arrays.asList("knowledge","directory"));
        rights.put("data", Arrays.asList("deletions"));
        rights.put("safety", Arrays.asList("safety"));
    }
}
