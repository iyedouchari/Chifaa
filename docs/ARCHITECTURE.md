# Architecture et navigation

```mermaid
flowchart TD
 subgraph Android [CHIFAA · Kotlin et Jetpack Compose]
 W[Bienvenue] --> R[Créer un compte]
 R --> A[Majorité 18+] --> C[Consentements sur une page · tout accepter ou personnaliser] --> T[Téléphone] --> O[OTP] --> P[Profil]
 W --> L[Se connecter] --> N[Téléphone et confirmation 18+] --> V[OTP et contrôle du compte]
 V --> U[Vérification des consentements et du profil]
 U --> H[PatientGraph · M1 à M7]
 P --> H
 W --> S[Espace équipe] --> I[Identifiant et mot de passe] --> B[StaffGraph · contrôle du rôle]
 B --> D[Demandes et consentements]
 B --> K[Édition et annuaire]
 B --> J[Relecture clinique]
 B --> F[Alertes]
 end
 H --> API[Express REST · JWT]
 B --> API
 API --> DB[(PostgreSQL chifaa)]
```

Les décisions d’inscription restent en mémoire jusqu’à la vérification du numéro et l’envoi transactionnel du profil. Un refus du service interrompt l’inscription. Un refus de santé ou d’enquête reste possible. Un numéro inconnu en connexion est redirigé par un message vers la création de compte.

La navigation racine ouvre un seul parcours. Les JWT ont des audiences distinctes. La reprise utilise le stockage privé chiffré par Android Keystore, puis vérifie le profil et les consentements ou la section du personnel auprès de l’API. La déconnexion efface le jeton local et la pile privée, puis tente la révocation serveur. La validité maximale est de 30 minutes pour la patiente et 15 minutes pour le personnel. La base Room ne sert qu’aux documents publics.

Le serveur vérifie le rôle et le compte actif. Aucun accès direct à la base depuis Android. La lecture des consentements par le responsable des données est limitée à une demande ouverte et journalisée.

## Retours et incidents

- Le bouton Retour depuis la connexion patiente ou équipe ramène à la bienvenue. Après un OTP incorrect, le code peut être corrigé. Après un OTP validé, une interruption réseau permet de relancer le contrôle du compte sans réutiliser le code.
- À l’inscription, le retour du téléphone mène au consentement enquête. Le retour du profil nécessite une nouvelle vérification du numéro. Le ticket expiré renvoie à la saisie du téléphone.
- Dans le suivi de santé, le bouton système ramène d’abord à l’historique. Le bouton de sortie de l’espace ramène à l’accueil patiente.
- Dans l’espace équipe, Retour ferme le formulaire, le détail, puis la liste. Depuis l’accueil, le bouton système quitte l’activité. Se déconnecter révoque explicitement la session et ramène à la bienvenue.
- La liste du personnel se recharge après une modification. La création d’une conversation ouvre son identifiant exact, même si les horodatages de plusieurs discussions sont identiques.
