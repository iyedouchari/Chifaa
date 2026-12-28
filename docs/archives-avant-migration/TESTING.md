# Testing status

Static verification: backend JavaScript syntax; Android XML and translated resource references; schema count 21 tables and 25 foreign keys.

Executed: npm test — 7 passing unit tests, 1 skipped integration test. Tests cover configuration, fictional phone normalization, authenticated encryption + HMAC, profile validation, age/consent validation, OTP expiry/attempts/cooldown, ticket consumption and registration transaction coordination (mock database).

Not executed: actual PostgreSQL schema/migration, integrated REST requests, Android Gradle build or emulator (the execution environment has no PostgreSQL server, no Android SDK and no cached npm dependencies). Static checks are not a successful integration test.

## Run integration test

Create and initialize a separate disposable test database using db/schema.sql. Set CHIFAA_TEST_DATABASE_URL to that DB URL, run npm ci and npm test in api/. Do not point tests at a shared or real DB. The test creates a synthetic account, checks the profile/registration endpoints, confirms service withdrawal blocks profile access, re-grants service consent and tests one-time tickets; then deletes the synthetic user. Retained fictitious consent evidence can remain.

## Android acceptance checks

1. Underage choice prevents progression.
2. OTP request, incorrect code and valid code.
3. Declining service stops registration; optional consent refusal permits registration.
4. Complete registration, view and edit profile, sign out and log in again.
5. Offline API/network failure returns readable error.
6. Switch device language to Arabic, verify translations and RTL.
7. Only debug allows HTTP; release client requires HTTPS.

In-app language change, persisted/resilient session, health and distress UI tests are pending.
