# CHIFAA frontend contracts

Both Android spaces call Express under /api/v1. PostgreSQL is only accessed by the server. See api.md for current request examples and limits. JSON encoded as UTF-8. Authentication uses Authorization Bearer with either a patient or staff JWT. The server derives ownership from the JWT. No caller-supplied patient ID is used for ownership. A missing or expired session returns 401. Insufficient consent or wrong role returns 403, malformed input 400, missing feature or record 404, duplicate/conflicting changes 409, throttling 429 and unavailable service 503. Errors use {error:{code,message}}. Each route independently enforces permissions. Both Android spaces require the HTTP API.

## Existing routes

| Screen | Tables | Method and route | Input → result | Access and validation |
|---|---|---|---|---|
| M1 age, phone, login | identities, users | POST /auth/otp/request | phone, age_confirmed_18plus → challenge_id, expires_in | Public, age true, international or eight Tunisian digits |
| OTP | identities | POST /auth/otp/verify | challenge_id, code → status and access_token or registration_ticket | Six digits, 5 attempts, 5 min |
| Consent screens | consents | GET /consents/texts | none → version, texts with purpose, required, fr, ar | Public |
| Registration | users, identities, consents | POST /auth/register | registration_ticket, age_confirmed_18plus, consent_version, consents {service,health,survey}, profile → user, access_token | Single-use ticket, adult, service true, optional explicit booleans |
| Session | — | POST /auth/logout | {} → status | Patient |
| M2 profile | users | GET or PUT /users/me | none or age_band, governorate, preferred_language → profile | Patient + service, schema age band, TN code and content language |
| M3 overview and history | health_profiles, health_profile_treatments, health_checkins, checkin_side_effects | GET /health-space | none → profile, history, catalogue | Patient + active service and health for all M3 calls |
| Journey | health_profiles, health_profile_treatments | PUT /health-space/profile | cancer_type, care_phase, diagnosis_period_band, diagnosis_year, facility_type, fertility_info_interest, treatments[] → same snapshot | Nullable fields, year 1950 to current, distinct treatments, mutually exclusive decline |
| Check-in | health_checkins, checkin_side_effects | POST /health-space/checkins | date, effects[] → same snapshot | ISO date no later than UTC today, distinct configured codes |
| M7 consent list and change | consents | GET /consents, PUT /consents/{encoded purpose} | none or given, version → consents[] newest first | Patient, current version, service needed for optional grants |
| B1 login | staff | POST /staff/login | login, password → access_token, section | Active Argon2 account, no MFA flag, separate 15 minute audience |
| Staff navigation and exit | staff | GET /staff/sections/{section}, POST /staff/logout | none → role and section, or 204 | Staff, matching section data/clinical/safety/content, active session |

## Patient features

All require a patient token and active service consent. All chat operations also require current health consent. Apply health consent before returning sensitive health records or using them in any new context. No sensitive records go into Room. All list filtering is local. Optional server-side filters are documented in api.md.

| Screen | Tables | Request | Success and constraints |
|---|---|---|---|
| M4 search, filters, reading | kb_items, v_kb_public | GET /library | {items: Article[]} with full public fields. Android displays French only. Only Clinically approved, expiry_date >= today, no published successor. Omit reviewer identity. |
| M6 directory, detail, dialer | organisations, organisation_languages | GET /directory | {items: Service[]} using org_id and all service fields plus languages[] and phone_validated boolean. Only validated phone numbers can open ACTION_DIAL in API mode. |
| M5 history, conversation and creation | chat_sessions, messages | GET /chat or POST /chat {} | {items: Session[]} newest first, new session first. Session includes session_id, started_at, channel, messages[] sorted ascending. |
| Send and orientation | messages, kb_items, safety_events | POST /chat/{session_id}/messages {message_text} | Same session list. Nonempty up to 2000 chars. Return message_id, sender_role, message_text, optional content_id, distress_flag, user_feedback. Server owns classification and event creation. No local event simulation. |
| Rate response | messages | PUT /chat/{session_id}/rating {message_id,user_feedback} | Same session list. Owned AI response, integer 1–5. |
| M7 export | users, consents, health tables, chat_sessions, messages, data_requests | GET /me/export | Current user object with profile, consents, authorized health, chats and request. Client formats JSON or CSV with one JSON section per row and saves through system picker. Exclude credentials, identity ciphertext, staff fields and other users. |
| Account request | data_requests | POST /me/deletion {record_type:"Deletion request"} | request_id, record_type, received_at. Return existing open request on retry. No direct deletion. |

## Protected staff routes

GET /staff/{area} returns {items:[...]} with the fields below. All mutations use POST /staff/{area}/{id}/{action} except creation at POST /staff/{area}/create. Return 200/201 with updated record or 204. The UI refetches the list. All IDs come from the selected record. Whitelist body fields server-side. Review and assignment transitions must be transactional.

| Area / tabs | Tables | Request fields and actions | Role and validation |
|---|---|---|---|
| knowledge list, detail, draft editor | kb_items, staff | GET; create, edit, version accept title, topic, content_text, language, source_type, source_reference, evidence_level, local_applicability, content_version, expiry_date. submit accepts {} | Content team writes drafts only. Clinical reviewer also reads. Title ≤200, topic ≤50, source type ≤25, vN.N, schema enums, future expiry. New version gets a new content_id and previous reference. |
| knowledge clinical queue | kb_items, staff | approve {review_date,expiry_date}, retire {} | Clinical reviewer only. Derive clinical_reviewer from session. review_date ≤ today < expiry_date. Draft with computed queue=review → Clinically approved → Retired. No new SQL status. Set original superseded_by only on approval. submitted_at persists the queue and previous_id links a version to its predecessor. |
| safety queue and assignment | safety_events, staff, chat_sessions | GET; update {reviewer_id,event_status,action_taken,referral_outcome} | Safety reviewer only. Validate active reviewer, enum values, sort Critical first. Set resolved_at on resolution, preserve on closure. Delay from flagged_at in seconds. Exclude patient and message content. |
| directory editor | organisations, organisation_languages | GET; create, edit with org_name, service_type, governorate, contact_phone, address, languages[], cost, verified_date, verification_method. verify {verification_method} | Content team. Schema categories and ISO governorate, at least one supported language, numeric phone, nonfuture date. Verification stamps today. Warning after 12 months. |
| deletions detail | data_requests, staff | GET; close {outcome,delete_account} | Data steward. Only Deletion request rows. Nonblank outcome, set handled_by and closed_at server-side. Set delete_account=true only after explicit confirmation to erase linked records. The default closes the request without deletion. |

Both Android spaces use the API exclusively. AT-007, AT-073, AT-044 and AT-022 remain unavailable.

GET /staff/deletions/{id}/consents is restricted to the data steward for open requests. See [navigation](ARCHITECTURE.md).

POST /chat returns items and the session_id of the newly created conversation. Android selects it by ID regardless of list order.
