# CHIFAA · une application Android en français

Une seule APK réunit l’espace patiente M1 à M7 et l’espace équipe B1 à B4. Le serveur Express expose l’API REST et utilise la base PostgreSQL chifaa. Les sources web historiques restent dans backoffice/ et api/staff/. Elles ne sont ni compilées ni servies par le projet Android. Les documents précédents sont conservés dans docs/archives-avant-migration/ et les PDF d’origine restent inchangés.

## Démonstration vérifiée

[Compte patiente et espace équipe](docs/TEST_ACCOUNTS.md) · [Recette et commandes](docs/TESTING.md) · [Résultats et fichiers modifiés](docs/PROGRESS.md).

Sur le poste local, lancer l’API puis ouvrir **mobile** dans VS Code. La tâche Android utilise le Wrapper du projet. Le raccourci de compilation est Ctrl+Maj+B. L’émulateur utilise `http://10.0.2.2:8080/api/v1`. Pour le compte déjà enregistré, choisir **Se connecter**, confirmer la majorité et ouvrir Messages sur CHIFAA_API_35. Le nom affiché peut être modifié ou effacé dans Mon profil. Le choix de l’arabe standard ou de la darija active la mise en page de droite à gauche après enregistrement.

Pour une base existante avec les migrations 001 à 004, exécuter une fois `node admin.js migrate-name` depuis api. Le droit de modification est limité à la colonne existante `identities.display_name_enc`. Sur ce poste la migration est déjà appliquée. Les identifiants de démonstration sont protégés par Windows. Le script local et les limites du catalogue sont détaillés dans [la fiche de démonstration](docs/TEST_ACCOUNTS.md).

## Démarrer sur le PC configuré

1. Double-cliquer sur **Demarrer CHIFAA** sur le Bureau ou sur [Demarrer-CHIFAA.cmd](Demarrer-CHIFAA.cmd) à la racine du projet. Le lanceur démarre PostgreSQL et Express si nécessaire, puis vérifie les 23 tables et l’API. Attendre les deux lignes [OK]. Garder le processus Express ouvert pendant la démonstration. Si un ancien serveur fonctionne en arrière-plan, saisir O pour le relancer dans cette fenêtre uniquement si nécessaire. Cette reprise interrompt les sessions du personnel et les OTP en cours.

2. Dans Android Studio, ouvrir mobile/, démarrer CHIFAA_API_35 puis lancer app. L’APK [CHIFAA-api.apk](mobile/app/build/outputs/chifaa/CHIFAA-api.apk) utilise http://10.0.2.2:8080/api/v1 depuis l’émulateur. HTTPS est obligatoire en production.
3. Choisir Créer un compte, Se connecter ou Espace équipe. La première connexion du personnel exige un identifiant précréé.

## SMS simulés

En développement, avec `DEMO_OTP=true` et `CHIFAA_EMULATOR_SMS=true` dans api/.env, ouvrir CHIFAA_API_35 puis demander le code dans CHIFAA. Lire le dernier SMS de 5556 dans les notifications ou dans Messages. Revenir dans CHIFAA et saisir les six chiffres. Le code expire en cinq minutes et ne fonctionne qu’une fois. Attendre 60 secondes entre deux demandes pour un même numéro.

Le SMS reste sur cet émulateur quel que soit le numéro fictif saisi. Si le SMS manque, vérifier le nom de l’AVD et l’accès de Node à la console ADB, puis demander un nouveau code après une minute. Utiliser uniquement des comptes fictifs sur ce poste. Aucun SMS réel n’est envoyé.

## Personnel

| Identifiant local | Rôle | Accès |
|---|---|---|
| contenu | Équipe contenu | Brouillons, versions, soumission et annuaire |
| clinique | Relecteur clinique | Relecture, approbation et retrait |
| securite | Référent sécurité | Alertes, attribution, actions et résolution |
| donnees | Responsable des données | Demandes de suppression et consentements associés |

Sur le PC d’installation, consulter son propre mot de passe dans un terminal privé en remplaçant contenu par son identifiant.

    powershell.exe -NoProfile -ExecutionPolicy Bypass -File ./api/staff-local.ps1 -Login contenu

Les quatre comptes historiques sont distincts des quatre nouveaux accès de démonstration. Sur une installation neuve uniquement, utiliser le même script avec -Initialize à la place de -Login contenu. Les mots de passe aléatoires sont protégés localement par Windows et hachés avec Argon2 côté serveur. Aucune inscription publique du personnel.

Voir [architecture et navigation](docs/ARCHITECTURE.md), [API](docs/api.md), [tests](docs/TESTING.md) et [recette](docs/RECETTE.md). Les modalités historiques de création de la base sont conservées dans [le README initial](docs/archives-avant-migration/README.md).

## Discussion et inscription

La migration db/migrations/004_chat_faq.sql installe les 41 entrées françaises de la discussion. Sur une base existante après la migration 003, lancer `node admin.js migrate-faq` depuis api/. Les correspondances utilisent les formulations et synonymes, en ignorant casse, accents et ponctuation. Les notes de 1 à 5 sont modifiables sur chaque réponse. Les renvois vers la bibliothèque ne créent pas de fiches cliniques.

La page de consentement permet de tout accepter ou de valider des choix facultatifs distincts. Les décisions restent enregistrées séparément avec le profil après vérification OTP. Les deux scénarios d’alerte fournis sont réservés à la démonstration. Les règles et ressources validées pour un déploiement réel restent à fournir.
### Mise à jour de l’espace équipe

Sur une base locale existante, arrêter l’API, puis lancer `node admin.js migrate-reviews` depuis `api/` et redémarrer l’API. La migration 006 ajoute la table des avis cliniques. Les nouvelles installations via le script de création de la base l’incluent.

