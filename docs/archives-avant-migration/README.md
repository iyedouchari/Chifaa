# CHIFAA — Android, Express, PostgreSQL et back-office

## Utiliser CHIFAA en français

L’application Android s’affiche uniquement en français, quelle que soit la langue du téléphone. Les langues indiquées dans l’annuaire décrivent les services disponibles. Les profils déjà enregistrés conservent leurs données.

Une seule application Android est distribuée, [CHIFAA-api.apk](mobile/app/build/outputs/chifaa/CHIFAA-api.apk). Elle appelle Express. Les modules M1 à M7 et B1 à B4 utilisent les routes du serveur. Les SMS de développement restent simulés côté serveur. Aucun code fixe ne permet de se connecter à l’application.

[Recette et limites des tests](docs/RECETTE.md)

L’APK fourni cible le téléphone par USB. Activer le débogage USB, autoriser le PC puis exécuter `adb reverse tcp:8080 tcp:8080`. Pour reconstruire cette version depuis mobile/, utiliser `.\gradlew.bat "-PchifaaApiBaseUrl=http://127.0.0.1:8080/api/v1" assembleDebug`.

## Serveur local installé

La base chifaa contient 21 tables et 26 clés étrangères depuis la migration 003. La clé supplémentaire relie une version de fiche à son prédécesseur. Le serveur écoute sur http://127.0.0.1:8080 et sert directement [le back-office](http://127.0.0.1:8080/staff/). Aucun second serveur n’est requis après compilation de React.

Pour lire le code OTP de développement dans le terminal de VS Code, ouvrir le dossier api/ et lancer la commande suivante. Elle remet le serveur local au premier plan. Cette opération termine les sessions du personnel et les codes OTP en cours.

    powershell.exe -NoProfile -ExecutionPolicy Bypass -File ./console.ps1

Le mot de passe initial de chaque compte est aléatoire et protégé par le compte Windows ayant fait l’installation. Depuis api/, remplacer contenu par le nom voulu. Ne pas partager le terminal ni copier ces secrets dans Git.

    powershell.exe -NoProfile -ExecutionPolicy Bypass -File ./staff-local.ps1 -Login contenu

| Identifiant | Rôle | Référence |
|---|---|---|
| contenu | Équipe contenu | CT-01 |
| clinique | Relecture clinique | CR-01 |
| securite | Référent sécurité | SR-01 |
| donnees | Responsable des données | DM-01 |

Les identifiants servent uniquement au projet local, sans MFA. La bibliothèque et l’annuaire commencent vides. Créer une fiche avec contenu, l’envoyer en revue puis l’approuver avec clinique. Dans le chat, TEST_DETRESSE déclenche le scénario fictif en développement. Le traitement de la suppression exige la case d’effacement et une confirmation supplémentaire.

Pour une nouvelle installation, compiler le dossier backoffice/ avec npm.cmd ci puis npm.cmd run build avant le démarrage d’Express. Depuis api/, appliquer node admin.js migrate sur une installation antérieure disposant de la migration 002 et des fichiers locaux .env et .env.admin. Le script setup-app-db.js inclut déjà 003 pour les nouvelles installations. La commande powershell.exe -ExecutionPolicy Bypass -File ./staff-local.ps1 -Initialize crée les quatre accès sur une installation vierge. Ne pas relancer l’initialisation dans cet espace déjà configuré.

## Démarrage dans VS Code

1. Depuis api/, exécuter `npm.cmd ci` lors de la première installation, puis `node verify-db.js` et `npm.cmd start`. Laisser le terminal visible pour lire le code SMS de développement.
2. Depuis mobile/, avec JDK 17+, SDK 37 et un émulateur API 35, exécuter les commandes suivantes.

       powershell.exe -ExecutionPolicy Bypass -File ./android.ps1 Setup
       powershell.exe -ExecutionPolicy Bypass -File ./android.ps1 Run

   Pour compiler uniquement, utiliser `.\gradlew.bat assembleDebug`. L’émulateur utilise http://10.0.2.2:8080/api/v1. Pour changer de serveur, passer `-PchifaaApiBaseUrl=https://serveur.example/api/v1`. HTTPS est obligatoire en production.
3. Depuis backoffice/, exécuter `npm.cmd ci` puis `npm.cmd run dev`. Ouvrir l’adresse affichée par Vite. Le proxy local transmet /api à Express sur le port 8080. Utiliser VITE_API_URL pour un autre serveur. Le personnel doit disposer de comptes actifs dans PostgreSQL.

## Tests du backend

Depuis api/ avec la configuration de développement locale, lancer les 14 tests, y compris les scénarios HTTP et les volumes du plan.

    $env:CHIFAA_ROLLBACK='1'
    node --test --test-concurrency=1 test/*.test.js

Le jeu de volume comprend 200 profils, 50 fiches, 30 services et 500 messages dans un schéma PostgreSQL distinct créé puis annulé dans une transaction. Le schéma public n’est pas alimenté par ce test.

## Vérification de la navigation

Les commandes Android ordinaires utilisent l’API configurée. Les deux parcours qui écrivent en base sont réservés à une session de test locale. Le script de test réutilise Express, une transaction PostgreSQL annulée et des comptes temporaires. Il ne crée aucune base supplémentaire. Les séquences PostgreSQL peuvent avancer. Utiliser uniquement l’installation locale de développement.

- Depuis api/, lancer `node --env-file=.env test/navigation-server.js` dans un terminal dédié. Le port 18080 est réservé aux tests. La session s’arrête après dix minutes. Redémarrer la session avant de répéter les inscriptions.
- Depuis mobile/, sur un émulateur démarré, exécuter `.\gradlew.bat "-PchifaaApiBaseUrl=http://10.0.2.2:18080/api/v1" connectedDebugAndroidTest`, puis recompiler avec `.\gradlew.bat assembleDebug` pour retrouver l’adresse normale.
- Depuis backoffice/, exécuter `npm.cmd run lint`, `npm.cmd run typecheck`, `npm.cmd test`, `npm.cmd run build` et `node browser.mjs`. Le dernier test utilise Edge et le port local 5178. Après le test Android et avant l’arrêt du serveur de navigation, définir $env:CHECK_PATIENT='1' pour inclure le traitement du signalement et de la suppression.
- Voir [l’état des interfaces](docs/FRONTEND_PROGRESS.md) et [les contrats API](docs/FRONTEND_API_CONTRACT.md).

## Current Windows workspace

The API uses the persistent PostgreSQL 17 database chifaa at 127.0.0.1 port 55438 as chifaa_app. No fictional patients are preloaded. The local cluster runs separately from the system service. After reboot, run the commented pg_ctl command on line one of api/.env with PostgreSQL 17 bin on PATH. Preserve api/.env and api/.env.admin and back up the database and encryption keys separately.

In VS Code from api/ verify the database and start Express in a visible terminal for simulated OTP codes.

    node verify-db.js
    npm.cmd start

GET http://127.0.0.1:8080/health/db should return 21 tables. Use fictional 00000000 for a new registration. Accept health consent to see Mon espace santé. React is served at http://127.0.0.1:8080/staff/ by Express. The local installation uses only chifaa. Four local staff accounts have been provisioned. Run npm.cmd test for unit tests. Never target the application database with integration tests.

Android from mobile/ with JDK 17+, SDK 37 and PowerShell

    powershell.exe -ExecutionPolicy Bypass -File ./android.ps1 Build
    powershell.exe -ExecutionPolicy Bypass -File ./android.ps1 Test

For a fresh Windows machine only, run npm.cmd ci then powershell.exe -ExecutionPolicy Bypass -File ./dev-db.ps1 and node setup-app-db.js from api/. These create a new isolated local cluster and provision the application once. Existing installations should skip setup. The manual alternative follows below.

Student project for women affected by breast cancer. **Fictional data only. No actual patient data, diagnoses or medication dosages.** This is a local demonstration, not a production healthcare service.

Architecture: Android (Kotlin / Jetpack Compose) → Express JSON REST API (Node.js) → PostgreSQL.

## Implemented in this milestone

- Original 21-table / 26-foreign-key relational model, hardened current-consent constraint and approved-content view.
- Configuration and canonical plus legacy health checks.
- Patient registration, adult gate, development-only simulated SMS, short-lived patient token.
- Three separate consent choices; pseudonymous profile and encrypted identity.
- Own-profile retrieval/editing; API endpoints for consent retrieval/withdrawal/re-grant.
- Android onboarding, login, separate consent pages, home/profile and editor (French only).
- [API contract](docs/api.md), [roadmap](docs/ROADMAP.md), [testing guide](docs/TESTING.md).

See docs/PROGRESS.md for health catalogue gaps and verification.

## 1. Database setup

Install PostgreSQL 13+ and Node.js 22 or newer. Use a dedicated local database containing only fictional information. In psql as your local database administrator:

    CREATE USER chifaa WITH PASSWORD 'replace_with_a_local_password';
    CREATE DATABASE chifaa OWNER chifaa;

For an empty database, from the project root:

    psql -U chifaa -h localhost -d chifaa -v ON_ERROR_STOP=1 -f db/schema.sql

Use UTF-8 for psql (PowerShell: $env:PGCLIENTENCODING = "UTF8").

For an existing DB created from the original ZIP, **back it up first** and apply only:

    psql -U chifaa -h localhost -d chifaa -v ON_ERROR_STOP=1 -f db/migrations/001_phase1_hardening.sql

Do not re-run the full schema on an existing database. The migration refuses conflicting existing records rather than deleting them. If you have manually seeded identities, use an empty development DB or migrate intentionally; the new HMAC and authenticated encryption format are not compatible with arbitrary existing hash values.

After either manual setup apply the following once. The Windows provisioning scripts already include this migration.

    psql -U chifaa -h localhost -d chifaa -v ON_ERROR_STOP=1 -f db/migrations/002_decisions.sql
    psql -U chifaa -h localhost -d chifaa -v ON_ERROR_STOP=1 -f db/migrations/003_workflows.sql

## 2. Start the API

    cd api
    cp .env.example .env

In PowerShell use Copy-Item .env.example .env instead. Edit DATABASE_URL to match your local credentials. Generate three distinct secrets by running the following command separately three times:

    node -e "console.log(require('crypto').randomBytes(32).toString('hex'))"

Assign them to JWT_SECRET, ENCRYPTION_KEY and PHONE_HASH_KEY. Keep the keys stable for your local fictional accounts and never commit .env. Leave NODE_ENV=development and DEMO_OTP=true for the local demonstration.

    npm ci
    npm run dev

Open http://localhost:8080/health/db. Expected: {"status":"ok","tables":21}. Legacy /sante and /sante/db still work.

## 3. Open and run Android

Open mobile/ (not the repository root) in Android Studio. Sync Gradle and install the SDK/JDK required by the supplied project configuration. The existing SDK/AGP/Gradle choices were retained; if unavailable, select a mutually supported toolchain with your teammate.

For the standard Android emulator the debug URL is already http://10.0.2.2:8080/api/v1.

For USB-connected Android:

    adb reverse tcp:8080 tcp:8080

Set chifaaApiBaseUrl=http://127.0.0.1:8080/api/v1 in your user-local Gradle properties (typically ~/.gradle/gradle.properties), resync and run. For a LAN API, use the accessible local IP only on a trusted development network.

HTTP is allowed in debug only. Release requires HTTPS; a released app additionally needs real SMS delivery, privacy/security controls and a reviewed deployment.

### First demo journey

1. Select age 18+ (underage choice does not create an account).
2. Use a fictional phone number such as 00000000.
3. Read the six-digit simulated code from the local API terminal. No real SMS is sent.
4. Verify the code. New accounts see three consent screens and then the profile form.
5. Save, view and edit the profile.
6. Sign out and sign in again using a new code.

Direct identifiers are encrypted. Tokens contain pseudonymous UUID/role; demo session stays in memory, not Android files. Expired sessions require phone verification again.

## 4. Tests

    cd api
    npm test

The unit tests can run before installing dependencies. The HTTP/PostgreSQL integration test is skipped unless CHIFAA_TEST_DATABASE_URL points to a separate disposable initialized database. See docs/TESTING.md.

## Team workflow

- API/database developer: api/, db/, shared API specification.
- Android developer: mobile/, shared API specification.
- Use reviewed feature branches, and don't commit secrets or generated build output.
- Neither Android nor the back-office connects directly to PostgreSQL.
