# Recette CHIFAA · Android et API

Le 26 décembre 2026, les vérifications ont été réalisées sur la base PostgreSQL chifaa et l’émulateur CHIFAA_API_35. Le serveur de navigation appelle le véritable code Express avec des données fictives temporaires dans une transaction séparée. Les comptes persistants ne sont pas utilisés dans la suite.

## Parcours vérifiés

| Zone | Exécution |
|---|---|
| Bienvenue | Écran en français, trois entrées, retour depuis les deux connexions et blocage des mineures |
| Inscription | Consentements regroupés avec acceptation globale ou personnalisée avant téléphone, acceptation ou refus de santé, OTP, création de profil et accès à l’accueil |
| Connexion | Confirmation de majorité, OTP incorrect puis correct, rechargement de la session après recréation de l’activité, déconnexion |
| Patiente | Modification du profil, retour dans le suivi, enregistrement du parcours et d’un suivi, bibliothèque, annuaire, conversation, notation, demande de suppression et retrait du consentement santé |
| Personnel | Connexion des quatre rôles, accès aux seules rubriques autorisées, restauration d’une session et déconnexion |
| Édition et clinique | Modification, soumission, approbation puis retrait d’une fiche fictive |
| Annuaire | Détection du retard, modification et vérification d’un service |
| Sécurité | Consultation d’une alerte critique, attribution et passage en cours |
| Données | Lecture limitée des consentements et suppression confirmée d’un compte fictif |
| API | Contrôle des rôles, isolation des accès, expiration des contenus, versions, export, suppression, identifiant des nouvelles conversations, anciennes pages web désactivées |

## Limites de la validation

Le test de reprise recrée l’activité Android. Il ne simule pas toutes les interruptions possibles du processus ou du réseau. Le test d’export parcourt le choix JSON et CSV sans contrôler le fichier final chez chaque fournisseur de stockage. La création d’une version de fiche et la résolution complète d’une alerte sont vérifiées au niveau API. Les parcours ne garantissent pas l’absence de défaut sur tous les appareils.

Les OTP de développement sont affichés dans la console du serveur. Les référentiels cliniques, les ressources et règles de détresse validées, les SMS réels et HTTPS restent nécessaires avant usage réel. Le mode de démonstration ne convient pas aux données réelles.


## Résultats

- 18 tests API, 4 tests unitaires Android et 8 tests sur émulateur réussis. Aucun test ignoré dans la suite finale.
- Android Lint signale 0 erreur et 41 avertissements, notamment sur les dépendances et les ressources inutilisées.
- La transaction des essais a été annulée. La base commune contient 22 tables et les quatre comptes du personnel.
- APK de développement reconstruite pour le port 8080, installée et lancée sur l’émulateur. L’ancienne route web /staff/ répond 404.
