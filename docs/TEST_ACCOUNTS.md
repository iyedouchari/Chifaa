# Comptes fictifs locaux

Dans CHIFAA, choisir **Se connecter** et saisir **50534992**. Confirmer la majorité. Lire le SMS simulé dans Messages sur CHIFAA_API_35. Le code change à chaque demande et expire après cinq minutes. Le SMS est livré uniquement à cet émulateur. Il faut DEV local, DEMO_OTP et CHIFAA_EMULATOR_SMS actifs, ainsi que l’accès à la console de l’AVD. Aucun code de production ni SMS mobile.

Le profil **Sara Demo**, 30–39 ans, Tunis, français, appartient au compte existant confirmé. Les trois décisions étaient positives, y compris le choix facultatif d’enquête. Le script conserve ce choix. L’espace santé contient un suivi fictif, des traitements, un intérêt pour la fertilité et six bilans. La bibliothèque propose trois ateliers de navigation fictifs et l’annuaire deux services fictifs. Le chat contient cinq conversations, quatre notes et un événement de test ouvert. Chercher le premier mot du titre d’une fiche de démo pour obtenir une réponse avec source. Les numéros de l’annuaire de démonstration sont injoignables depuis l’application.

## Espace équipe

| Rôle | Login | Section vérifiée |
|---|---|---|
| Administrateur | equipe.admin | Liste des comptes et états |
| Responsable des données | equipe.data | Demandes de suppression et consentements |
| Relecteur clinique | equipe.clinique | Relecture, approbation, retrait et notes agrégées |
| Référent sécurité | equipe.securite | File des alertes, affectation et résolution |
| Équipe contenu | equipe.contenu | Fiches, révisions et annuaire |

Depuis la racine avec Windows PowerShell, génération initiale et contrôle des données locales

    powershell -NoProfile -ExecutionPolicy Bypass -File .\api\demo-local.ps1

Pour consulter un seul accès dans un terminal privé sur le même compte Windows, remplacer le login selon le tableau.

    powershell -NoProfile -ExecutionPolicy Bypass -File .\api\demo-local.ps1 -Login equipe.data

Les mots de passe aléatoires sont hachés avec Argon2 dans PostgreSQL. Le fichier local api/.env.demo.xml est protégé par Windows DPAPI et ignoré par Git. Il est lié à la session Windows de création. Le script vérifie le rôle, le hachage, l’activation et la connexion de chaque compte. Il ne remplace aucun compte existant en conflit. Le scénario est réservé à la base chifaa sur 127.0.0.1 en développement. Le script utilise Express, Supertest et PostgreSQL avec une livraison du code en mémoire uniquement pour son propre appel OTP.

La réexécution complète les activités absentes et vérifie les données après reconnexion. Elle exige une identité de démonstration reconnue. Pour une identité déjà existante avec un pseudonyme modifié, le propriétaire doit confirmer qu’il s’agit bien du compte fictif avant de fournir son UUID dans CHIFAA_CONFIRMED_DEMO_PID. Le script respecte les décisions du compte existant. Si le consentement au service ou à la santé a été retiré, il interrompt la préparation des activités. La patiente peut redonner son accord depuis l’application.

Les quatre nouveaux comptes ont le second facteur inactif à la création en développement. Les comptes existants conservent leur configuration. L’API refuse actuellement un compte qui exige un second facteur. La connexion MFA complète reste à intégrer.
