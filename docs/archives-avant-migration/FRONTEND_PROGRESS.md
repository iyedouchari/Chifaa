# CHIFAA – Interfaces en français, API uniquement

Les clients Android et React appellent Express. Le mode local, son code de connexion, ses comptes et ses jeux de données ont été retirés. Les informations publiques récupérées par API peuvent être conservées par Room. Les écrans ne proposent pas de données de substitution quand une route manque.

## Périmètre

| Module | Écrans et navigation | Disponibilité côté serveur |
|---|---|---|
| M1 | Accueil, âge, téléphone, OTP, trois consentements, profil initial, déconnexion | Routes disponibles. SMS simulé dans le terminal Express en développement |
| M2 | Accueil, consultation, édition, retour au profil et à l’accueil | GET et PUT /users/me. Interface en français |
| M3 | Profil santé, traitements, bilans datés, historique et graphique | Routes disponibles sous /health-space. Listes officielles des phases et effets manquantes |
| M4 | Bibliothèque, recherche, thèmes, détail, cache | GET /library et /knowledge disponibles |
| M5 | Conversations, saisie, sources, évaluation et aide | Routes /chat disponibles avec consentements service et santé |
| M6 | Annuaire, filtres, détail et appel conditionné à un numéro validé | GET /directory disponible |
| M7 | Consentements, retrait, réactivation, export JSON/CSV, demande de suppression | Consentements disponibles. GET /me/export et POST /me/deletion disponibles |
| B1 | Connexion, accès par rôle, refus d’accès et déconnexion | Routes du personnel disponibles. Quatre comptes locaux actifs |
| B2 | Bibliothèque, brouillons, révision et retrait | Routes /staff/knowledge disponibles |
| B3 | Alertes, affectation, actions et résolution | Routes /staff/safety disponibles |
| B4 | Annuaire, édition et vérification | Routes /staff/directory disponibles |
| Responsable des données | Demandes de suppression et clôture | Routes /staff/deletions disponibles |

## Vérification

Le projet utilise une seule activité Android, MainActivity. Les autres écrans sont des destinations Compose. MainActivity.kt gère l’authentification et le profil, Portal.kt les destinations, Privacy.kt les sous-écrans de consentement et d’export. Browse.kt, Chat.kt et HealthSpace.kt appellent le client HTTP et le dépôt de données. Le personnel utilise backoffice/src/main.tsx, Workspace.tsx, Editor.tsx et service.ts.

Les tests utilisent api/test/navigation-server.js, qui lance le même createApp sur le port de test 18080 avec une transaction annulée en fin de session. Les identifiants et le code OTP de test ne sont jamais acceptés par le serveur normal. Le fichier APK livré est configuré sur le port 8080. Voir README.md pour reproduire les contrôles.

- Android : AgeGateTest, HealthUiTest et PortalTest contrôlent les écrans, le retour à l’accueil, le profil, la saisie d’un bilan, le retrait du consentement santé le chat, la note et la demande de suppression.
- Web : workflow.test.ts vérifie les autorisations et les validations. browser.mjs utilise Edge pour vérifier les quatre rôles, le refus d’accès, les liens, le retour et la déconnexion.
- Le parcours Android et le parcours Edge ont partagé la même transaction. Le référent a pu traiter le signalement et le responsable des données a confirmé la suppression du compte fictif. Le test ne déclenche pas d’appel téléphonique réel ni de sauvegarde sur le stockage externe.

Les requêtes et les règles d’accès sont décrites dans [FRONTEND_API_CONTRACT.md](FRONTEND_API_CONTRACT.md).
