# CHIFAA REST API

Base URL: /api/v1. UTF-8 JSON. Protected endpoints require Authorization: Bearer <access_token>. The backend uses the patient's authenticated UUID, never an arbitrary UUID provided by the client.

## Health checks

GET /health → {"status":"ok"}
GET /health/db → {"status":"ok","tables":21} or HTTP 503 if database unavailable/incomplete. Legacy /sante and /sante/db also work.

## Registration/login

| Method | Path | Input | Result |
|---|---|---|---|
| POST | /auth/otp/request | phone, age_confirmed_18plus=true | challenge_id, expires_in (300 seconds) |
| POST | /auth/otp/verify | challenge_id, code (six-digit string) | status=authenticated + access_token, OR status=registration_required + registration_ticket |
| GET | /consents/texts | none | version, fictional, array of consent texts (purpose, required, fr, ar) |
| POST | /auth/register | registration_ticket, age confirmation, consent_version, consents, profile | HTTP 201: status, access_token, user |

OTP request:

    {"phone":"00000000","age_confirmed_18plus":true}

Registration payload (replace ticket with response):

    {
      "registration_ticket":"<registration_ticket>",
      "age_confirmed_18plus":true,
      "consent_version":"v0.2",
      "consents":{"service":true,"health":false,"survey":false},
      "profile":{"age_band":"18–29","governorate":"TN-11","preferred_language":"French"}
    }

Service consent is mandatory. Optional refusals create Declined rows with decided_at, null given_at and In-app capture. Demo text is versioned v0.2 and explicitly fictional. OTP is printed in the local API terminal, not returned in the HTTP response. Challenge lifetime 5 minutes; cooldown 60 seconds; 5 wrong tries; ticket lifetime 15 minutes, single use; access token lifetime 30 minutes.

## Profile

GET /users/me — current user's pseudonymous profile.
PUT or PATCH /users/me — editable profile fields (age_band, governorate, preferred_language, same structure as profile above). Requires current service consent. No phone or name returned.

Response fields: user_pid, age_band, governorate, preferred_language, registration_date, last_active_date, age_confirmed_18plus.

Age bands: 18–29, 30–39, 40–49, 50–59, 60+ (en dashes).
Governorates: 24 codes in schema.sql.
Preferred language (content): Darija, French, MSA, Mixed.

## Consents

GET /consents — {"consents":[...]} including grant/withdrawal/expiry history for the current user.
PUT or PATCH /consents/:purpose — URL-encode Service use, Health data, Survey; body:

    {"given":true,"version":"v0.2"}

Use given=false to withdraw. Consent management remains accessible when service consent is withdrawn for re-grant; profile access is denied. Optional grant requires active service consent. Android implements onboarding and service re-grant; general consent management UI is part of future M7.

## Errors

JSON: {"error":{"code":"INVALID_REQUEST","message":"..."}}.
400 invalid input/OTP, 401 invalid/expired authentication, 403 service consent required, 409 account conflict, 429 OTP cooldown, 503 unavailable service, 500 unexpected error.

Health data, staff access, directory, chatbot and privacy-export/deletion workflows are not exposed yet.

## Additional routes under /api/v1

POST /auth/logout revokes the current JWT until expiry in this process. Android clears memory even offline. Server restart loses patient revocations. Single-process development only.

POST /staff/login takes login and password. Returns access_token and section. Disabled and MFA-enabled accounts are denied. Argon2 staff tokens have audience chifaa-staff, expire after 15 minutes and require an active server session. GET /staff/sections/{data|clinical|safety|content} requires Data steward, Clinical reviewer, Safety reviewer or Content team respectively. POST /staff/logout ends the session (204). Restart ends staff sessions.

All health requests require patient bearer plus current service and health consent. Missing consent returns 403. Success returns profile, history (ascending date) and catalogue. Ownership comes from the JWT.

- GET /health-space reads the complete space.
- PUT /health-space/profile replaces the profile. Example body
  `{"cancer_type":"Breast","diagnosis_period_band":"<1 yr","diagnosis_year":2026,"facility_type":"Public hospital","fertility_info_interest":false,"treatments":["Surgery"]}`
  Treatments is required and may be empty. Other fields are nullable. care_phase accepts configured codes only.
- POST /health-space/checkins creates a dated entry (201). Example body
  `{"date":"2025-01-01","effects":[]}`
  Dates use YYYY-MM-DD up to UTC today. Effects are distinct catalogue codes. Empty means no selections recorded.

## Parcours M4 à M7 et B2 à B4

Les routes suivantes sont implémentées sous /api/v1. Les formats complets et champs des formulaires figurent dans FRONTEND_API_CONTRACT.md. Les listes répondent par {items:[...]}. Les opérations d’écriture refusent les champs inconnus et les conflits de cycle de vie renvoient 409.

### Bibliothèque
- GET /knowledge ou /library, filtres facultatifs q, topic et language. GET /knowledge/:id ou /library/:id. Consentement de service obligatoire. Les remplacements approuvés excluent définitivement leurs prédécesseurs de la vue publique.
- GET /staff/knowledge pour les deux rôles éditoriaux. Content team utilise POST /staff/knowledge/create puis POST /staff/knowledge/:id/edit, /submit ou /version. Clinical reviewer utilise /approve et /retire. Les mutations sont consignées dans access_log. La file de revue utilise submitted_at sur un brouillon.
- Une source retirée ou expirée est également masquée dans les réponses historiques du compagnon.

### Annuaire
- GET /directory et /directory/:id. Filtres q, governorate et service_type. GET /staff/directory et /staff/directory/:id exigent Content team. POST /staff/directory/create et /staff/directory/:id/edit remplacent les langues dans la même transaction. POST /staff/directory/:id/verify utilise verification_method et la date du serveur.
- La vérification administrative ne valide pas automatiquement un numéro fictif. phone_validated vaut false à la création ou au changement de numéro. Seuls les numéros réels validés séparément sont éligibles à l’appel.

### Conversations et sécurité
- GET /chat, POST /chat {}, POST /chat/:id/messages {message_text}, PUT /chat/:id/rating {message_id,user_feedback}. Service et santé v0.2 requis, note entière 1 à 5 uniquement sur la réponse du compagnon dans sa propre conversation.
- Les messages sont stockés en clair dans PostgreSQL, associés au pseudonyme. Ne saisir aucune donnée réelle. La détection est une recherche par expressions et non un dispositif médical. TEST_DETRESSE est uniquement un marqueur de test en développement. Aucune alerte externe n’est envoyée.
- GET /staff/safety ou /staff/safety/:id, filtres severity et event_status. POST /staff/safety/:id/update. Open → In progress → Resolved → Closed. Une action doit être renseignée avant résolution. Un événement attribué ne peut être modifié que par son référent. L’API ne transmet ni texte libre ni identifiant patient au personnel de sécurité.

### Données personnelles
- GET /me/export renvoie les données du compte courant. Le client sérialise en JSON ou CSV. Sans consentement santé, le parcours et les discussions sont omis. Aucun secret interne ni numéro de téléphone.
- POST /me/deletion {record_type:"Deletion request"} réutilise la demande en attente. GET /staff/deletions et GET /staff/deletions/:id sont réservés au Data steward.
- POST /staff/deletions/:id/close {outcome,delete_account}. La suppression exige le booléen true. Elle efface le compte et les données dépendantes par CASCADE. Les preuves prévues par le schéma sont dissociées par SET NULL. Le serveur contrôle l’existence du compte à chaque requête. Ne pas inscrire de données identifiantes dans outcome.
