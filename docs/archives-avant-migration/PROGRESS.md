# CHIFAA – Backend connecté

La migration db/migrations/003_workflows.sql est appliquée à chifaa. 21 tables, 26 clés étrangères, 61 contraintes CHECK et aucune contrainte non validée. Le serveur utilise le rôle chifaa_app. La console des quatre rôles est accessible sous /staff/.

| Module | Réalisation | Vérification |
|---|---|---|
| M1, M2, B1 | Validation du compte pour chaque jeton, consentements v0.2, gestion de quatre rôles et comptes locaux | Tests OTP, profil, autorisations et connexions réelles |
| M3 | Gestion du parcours et des bilans avec consentement | Écriture et historique vérifiés. AT-007 et AT-073 à fournir |
| M4, B2 | api/src/modules/knowledge, versions, file clinique, publication, recherche et retrait | Supertest et parcours Edge |
| M6, B4 | api/src/modules/directory, filtres, langues, dates de vérification | Supertest et parcours Edge |
| M5, B3 | api/src/modules/chat et safety, recherche, refus, notes, signalements et suivi | Scénario Android vers Edge réussi |
| M7 | api/src/modules/privacy, export, demande unique, clôture et suppression confirmée | Contrôles de propriété, invalidation du jeton et dissociation vérifiés |
| Validation | api/test/rollback.js, workflows.test.js, volume.test.js, navigation-server.js, backoffice/browser.mjs | 14 tests backend, 6 tests Android, 3 tests React et navigation Edge réussis |

Les comptes de test, les 200 profils, 50 fiches, 30 services et 500 messages du scénario de volume ne sont pas conservés. Les quatre comptes locaux de travail sont distincts. Voir README.md et docs/api.md. L’ancienne section ci-dessous est un historique antérieur à cette livraison.

## Historique

# CHIFAA progress · 2026-12-25

| Module and task | Status | Changed files | Verification | Remaining work |
|---|---|---|---|---|
| 0 · PostgreSQL and API | Completed | api/dev-db.ps1, setup-app-db.js, verify-db.js, src/app.js, src/server.js, .gitignore | PostgreSQL 17.12 chifaa, 21 tables, 21 PK, 25 FK, 61 checks, zero unvalidated constraints. Live health and DB endpoints OK | Local cluster requires manual startup after reboot. Preserve .env and .env.admin |
| M1 · registration, consent and logout | Completed | db/migrations/002_decisions.sql, api/src/modules/auth and consents, middleware/authenticate.js, api/test/core.test.js and integration.test.js, Android MainActivity.kt and ChifaaApi.kt | PostgreSQL registration, returning login, declines, service re-grant and logout passed | Simulated SMS and temporary wording only. Session revocations in process memory |
| M2 · own profile and language | Completed | MainActivity.kt, AgeGateTest.kt, mobile/android.ps1 | API profile read/write and unauthenticated denial passed. Debug build passed | Device verification pending |
| B1 · staff roles | Completed | api/package*.json, staff/, src/modules/staff/routes.js, test/staff.test.js | All four roles, wrong passwords, disabled accounts, cross-role and patient isolation, logout passed | React chosen because no staff client existed. Manual browser walkthrough pending. MFA accounts fail closed |
| M3 · health profile, history and daily chart | In Progress | api/src/modules/health/, test/integration.test.js, Android HealthSpace.kt, MainActivity.kt, ChifaaApi.kt, values*/health.xml, HealthUiTest.kt | API consent denial before grant and after withdrawal, profile replacement, invalid dates, chronology passed | Official catalogue missing |
| M3 · care phase and side effect selections | Blocked | api/src/modules/health/catalogue.json | Unknown codes rejected | Obtain v0.5 AT-007 (7) and AT-073 (11). Supply code, fr and ar per item, add versioned SQL checks, verify multi-select round trip. No invented categories |
| Android UI execution | Pending | AgeGateTest.kt, HealthUiTest.kt | Debug APK, unit task and instrumentation APK compiled. Zero device tests confirmed. Emulator work stopped by request | If resumed, run android.ps1 DeviceTest and verify registration through history in French and Arabic |

Nine Node tests passed with no skips against a separate PostgreSQL test database. Removed the temporary demo and test databases after testing. Only chifaa remains as an application database. No existing database was reset. README.md and docs/api.md describe setup and routes. No Git metadata or separate original requirements document was present. Later catalogue constraints AT-044, AT-032 and AT-022 remain as supplied outside this scope.
