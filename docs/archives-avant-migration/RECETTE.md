# Recette locale CHIFAA

Version française, API Express et base PostgreSQL chifaa. L’APK de développement livré utilise http://127.0.0.1:8080/api/v1 via USB. Depuis le PC, autoriser le débogage du téléphone et exécuter `adb reverse tcp:8080 tcp:8080`. Le serveur doit rester actif. Voir le README pour le code OTP en console.

## Contrôles exécutés

| Périmètre | Résultat |
|---|---|
| PostgreSQL | 21 tables, 26 clés étrangères, 61 contraintes CHECK, 4 comptes du personnel. Aucune patiente persistante après les essais. |
| M1 à M3 | Tests API de l’inscription, du profil, des consentements et de l’accès aux données de santé. Lien vers une recherche « fertilité » ajouté selon le choix du profil. |
| M4 et B2 | Publication, recherche, versions, retrait et expiration contrôlés par API. Correction du statut absent de la réponse publique. Quatre tests Kotlin du filtrage. |
| M5 et B3 | Tests API de conversation, source, notation, priorité de la détresse et suivi. Déclencheur de développement uniquement. |
| M6 et B4 | Tests API de vérification, langues et permissions. Parcours annuaire dans Edge. |
| M7 | Export, clôture, suppression et dissociation des preuves testés par API. |
| B1 | Tests des rôles, révocation et désactivation. Connexions dans Edge. |
| Volume | 200 profils, 50 fiches, 30 services et 500 messages dans une transaction annulée. Ce contrôle porte sur les volumes, pas sur les performances sous charge. |
| Compilation | API 15 tests réussis sans omission. Web 3 tests réussis, ESLint, TypeScript et Vite réussis. Android 4 tests réussis, APK et tests instrumentés compilés. Lint 0 erreur, 33 avertissements. |

## Limites

Aucun téléphone détecté. Aucun émulateur lancé. Les tests instrumentés de cette version restent à exécuter. Vérifier sur téléphone la navigation, le retour depuis la recherche fertilité, la lecture hors connexion, le retrait d’une fiche après reconnexion, les fichiers exportés, le composeur téléphonique et l’accessibilité. Le rechargement automatique concerne l’écran de consultation ouvert, hors mode déconnecté manuel. Les opérations web sur une alerte et une demande provenant du téléphone restent à rejouer ensemble.

Les listes des phases et effets secondaires sont vides. Les référentiels cliniques, les règles de détresse, les textes d’aide et les contenus réels doivent être validés avant usage réel. L’envoi SMS réel et le déploiement HTTPS restent à configurer. Aucun essai avec des données médicales réelles.
