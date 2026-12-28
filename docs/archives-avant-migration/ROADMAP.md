# CHIFAA continuation plan

## Phase 1 — foundation, initial M1 and M2

- [x] Retain Node.js/Express, PostgreSQL, Kotlin/Compose.
- [x] Correct .env.example, health endpoints, network permission and debug cleartext.
- [x] Keep 21-table schema; enforce current-consent uniqueness and content approval metadata.
- [x] Implement initial backend registration, simulated OTP, encryption, phone HMAC, JWT, profile, consent API.
- [x] Implement initial Android age gate, phone verification, consent screens, profile, translations.
- [x] API contract and unit tests.
- [ ] Verify real PostgreSQL migration, integrated REST flow and Android build locally.
- [ ] Richer navigation, lifecycle-safe session/UI architecture, in-app interface language switch, full M7 consent UI, token renewal or revocation.
- [ ] Confirm approved consent wording, data catalogue and retention policies; replace demo text.

## Phase 2 — next: B1 (staff), M3 (health), M4/B2 (library)

Backend: staff login with Argon2, staff authorization, audit; health profile and check-in repositories, consent-gated operations and validation; knowledge search through approved/unexpired view, clinical workflow and content versioning.

Android: navigation, health screens, library search/details. Add Room cache for approved library/directory resources; no health data in initial offline cache.

Back-office: agree with supervisor on a protected web UI or staff-only Android area, then implement login, content creation and clinical review.

## Phase 3 — M6/B4, M5/B3

Directory, filters, verification, offline cache, call button.
Knowledge-retrieval chat (no external AI required); supervisor-provided distress keywords, fictional authorized help resources, safety queue and review. Clarify sensitive free-text consent.

## Phase 4 — M7, quality and delivery

Data export, deletion workflow with retained evidence, consent UI, accessibility, language switch, catalogue constraints, staff audit restrictions, fictional seed generator (200 patients, 50 articles, 30 services, 500 messages), OpenAPI specification, tests and deployment.

## Phase 5 — bonus

Educational games M8, satisfaction survey M9, request management, audit UI and aggregate dashboard with groups under 5 suppressed.

## Open specifications

Catalogue v0.5: AT-007, AT-073, AT-044, AT-022, AT-032, Q-08. Exact approved resource list, distress mapping, medical limits, privacy retention/deletion and consent wording. Do not invent real medical content or catalogue values.
