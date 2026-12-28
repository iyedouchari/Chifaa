# Vérifier CHIFAA

Depuis api/ sur le PC de développement, lancer les tests Node.js dans un schéma temporaire transactionnel de la base chifaa.

    $env:CHIFAA_ROLLBACK='1'
    node --test --test-concurrency=1 test/*.test.js

Pour les tests Android, démarrer CHIFAA_API_35 sans données réelles et lancer depuis api/ le serveur isolé. Utiliser un démarrage neuf du serveur pour chaque suite. Il annule sa transaction après dix minutes ou à la réception de navigation-stop.log.

    node --env-file=.env test/navigation-server.js

Depuis mobile/ dans un autre terminal, exécuter les commandes suivantes. Les tests instrumentés installent et désinstallent une APK de test sur l’appareil de développement. Le test de reconnexion attend le délai OTP.

    .\gradlew.bat "-PchifaaApiBaseUrl=http://10.0.2.2:18080/api/v1" connectedDebugAndroidTest
    .\gradlew.bat assembleDebug testDebugUnitTest lintDebug
    .\gradlew.bat installDebug

Le port normal est 8080. Ne pas distribuer la version de test sur le port 18080. La version de développement sert uniquement aux essais avec des données fictives.

## Recette locale sur Windows

Depuis la racine du projet dans PowerShell, démarrer le cluster via le lanceur du README. La base existante n’a besoin que de la migration 005 si cette permission est absente. Le contrôle SQL direct et les tests transactionnels utilisent les commandes suivantes.

    cd api
    node verify-db.js
    $env:CHIFAA_ROLLBACK='1'
    node --test --test-concurrency=1 test/*.test.js

Les tests d’intégration créent un schéma temporaire sur le cluster local et annulent la transaction. Pour la démonstration persistante, les comptes réels locaux sont préparés par demo-local.ps1. Le mode de contrôle optionnel ci-dessous crée un compte fictif distinct, le modifie puis exécute la suppression exclusivement sur la demande de ce compte. Il laisse les preuves d’audit prévues par le schéma. Les codes OTP de ce contrôle restent dans le processus.

    $env:CHIFAA_DEMO_CHECK='1'
    powershell -NoProfile -ExecutionPolicy Bypass -File .\demo-local.ps1
    Remove-Item Env:CHIFAA_DEMO_CHECK

Pour la suite Compose, démarrer `node --env-file=.env test/navigation-server.js` dans api. Les identifiants de test et la simulation OTP sont confinés à la transaction locale sur 18080. Chaque suite doit commencer avec un serveur neuf, car une suite consomme les OTP et modifie ses propres brouillons. Dès la fin des tests, créer le fichier vide api/navigation-stop.log, attendre le message de rollback et retirer ce fichier avant la prochaine suite.

Depuis mobile dans un second terminal PowerShell

    $env:GRADLE_USER_HOME="$HOME/.gradle-chifaa"
    .\gradlew.bat --offline clean assembleDebug testDebugUnitTest assembleDebugAndroidTest
    .\gradlew.bat --offline "-PchifaaApiBaseUrl=http://10.0.2.2:18080/api/v1" connectedDebugAndroidTest
    .\gradlew.bat --offline installDebug
    & "$env:LOCALAPPDATA/Android/Sdk/platform-tools/adb.exe" shell am start -W -n com.example.chifaa/.MainActivity

Le mode hors ligne concerne les dépendances Gradle déjà présentes sur ce PC. Le serveur réel écoute sur le port 8080. Vérifier `GET /health/db`, puis se connecter depuis l’émulateur avec les [accès de démonstration](TEST_ACCOUNTS.md). Vérifier le nom d’accueil, le profil, les dates, les libellés et les sources après redémarrage. Le rapport détaillé distingue les parcours Express/PostgreSQL, les tests Android et le contrôle sur le compte permanent.
