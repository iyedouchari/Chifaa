-- =====================================================================
-- CHIFAA — PostgreSQL schema (16 main tables + 5 association tables)
-- Requires PostgreSQL 13+ (gen_random_uuid() is built in).
-- All timestamps are TIMESTAMPTZ (stored in UTC); dates are DATE.
-- Items marked TODO(AT-xxx) depend on catalogue v0.5 values that are
-- not in the brief: get the exact lists from the supervisor.
-- =====================================================================

BEGIN;

-- ---------------------------------------------------------------------
-- Reusable domain: the 24 Tunisian governorates (ISO 3166-2:TN)
-- ---------------------------------------------------------------------
CREATE DOMAIN governorate_code AS CHAR(5)
  CHECK (VALUE IN (
    'TN-11','TN-12','TN-13','TN-14',
    'TN-21','TN-22','TN-23',
    'TN-31','TN-32','TN-33','TN-34',
    'TN-41','TN-42','TN-43',
    'TN-51','TN-52','TN-53',
    'TN-61',
    'TN-71','TN-72','TN-73',
    'TN-81','TN-82','TN-83'
  ));

-- ---------------------------------------------------------------------
-- Sequences used to build formatted IDs (CS-00001, KB-0001, ...)
-- ---------------------------------------------------------------------
CREATE SEQUENCE consent_seq;
CREATE SEQUENCE kb_seq;
CREATE SEQUENCE org_seq;
CREATE SEQUENCE request_seq;
CREATE SEQUENCE game_module_seq;

-- =====================================================================
-- STAFF (created first: referenced by kb_items, safety_events, ...)
-- =====================================================================
CREATE TABLE staff (
  staff_id       VARCHAR(10) PRIMARY KEY,                 -- e.g. SR-02, CR-03
  login          VARCHAR(100) NOT NULL UNIQUE,
  password_hash  VARCHAR(255) NOT NULL,                   -- Argon2 / bcrypt
  role           VARCHAR(20) NOT NULL
                 CHECK (role IN ('Data steward','Clinical reviewer',
                                 'Safety reviewer','Content team','Admin')),
  mfa_enabled    BOOLEAN NOT NULL DEFAULT TRUE,
  active         BOOLEAN NOT NULL DEFAULT TRUE,           -- never deleted, only deactivated
  created_at     TIMESTAMPTZ NOT NULL DEFAULT now()
);

-- =====================================================================
-- USERS (pseudonymous profile) + IDENTITIES (direct identifiers)
-- =====================================================================
CREATE TABLE users (
  user_pid              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  age_band              VARCHAR(10) NOT NULL
                        CHECK (age_band IN ('18–29','30–39','40–49','50–59','60+')),
  governorate           governorate_code NOT NULL,
  preferred_language    VARCHAR(10) NOT NULL
                        CHECK (preferred_language IN ('Darija','French','MSA','Mixed')),
  access_channel        VARCHAR(10)
                        CHECK (access_channel IN ('App','Web','WhatsApp','Voice')),
  age_confirmed_18plus  BOOLEAN NOT NULL CHECK (age_confirmed_18plus = TRUE),
  registration_date     DATE NOT NULL DEFAULT CURRENT_DATE,
  last_active_date      DATE,
  CONSTRAINT chk_last_active CHECK (last_active_date IS NULL
                                    OR last_active_date >= registration_date)
);

CREATE TABLE identities (
  identity_record_id  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  user_pid            UUID NOT NULL UNIQUE
                      REFERENCES users(user_pid) ON DELETE CASCADE,
  phone_number_enc    BYTEA NOT NULL,                     -- encrypted by the API
  phone_hash          CHAR(64) NOT NULL UNIQUE,           -- keyed HMAC-SHA-256 hex, used to find the account at login
  display_name_enc    BYTEA,
  created_at          TIMESTAMPTZ NOT NULL DEFAULT now()
);

-- =====================================================================
-- CONSENTS (kept as proof: user_pid is nulled on account deletion)
-- =====================================================================
CREATE TABLE consents (
  consent_id       VARCHAR(8) PRIMARY KEY
                   DEFAULT 'CS-' || lpad(nextval('consent_seq')::text, 5, '0')
                   CHECK (consent_id ~ '^CS-[0-9]{5}$'),
  user_pid         UUID REFERENCES users(user_pid) ON DELETE SET NULL,
  consent_purpose  VARCHAR(25) NOT NULL
                   CHECK (consent_purpose IN ('Service use','Health data',
                          'AI training reuse','Research interview','Survey',
                          'Usability test','Recording')),
  consent_version  VARCHAR(10) NOT NULL CHECK (consent_version ~ '^v[0-9]+\.[0-9]+$'),
  consent_status   VARCHAR(10) NOT NULL
                   CHECK (consent_status IN ('Given','Withdrawn','Expired')),
  given_at         TIMESTAMPTZ NOT NULL,
  withdrawn_at     TIMESTAMPTZ,
  capture_method   VARCHAR(20) NOT NULL
                   CHECK (capture_method IN ('In-app','Written form','Recorded verbal')),
  CONSTRAINT chk_withdrawn_after_given CHECK (withdrawn_at IS NULL OR withdrawn_at >= given_at),
  CONSTRAINT chk_withdrawn_set CHECK (consent_status <> 'Withdrawn' OR withdrawn_at IS NOT NULL)
);
CREATE INDEX idx_consents_user ON consents(user_pid, consent_purpose);
CREATE UNIQUE INDEX uq_consents_current ON consents(user_pid, consent_purpose)
  WHERE user_pid IS NOT NULL AND consent_status = 'Given';

-- =====================================================================
-- HEALTH DATA
-- =====================================================================
CREATE TABLE health_profiles (
  user_pid                UUID PRIMARY KEY
                          REFERENCES users(user_pid) ON DELETE CASCADE,
  cancer_type             VARCHAR(25)
                          CHECK (cancer_type IN ('Breast','Cervical','Other','Prefer not to say')),
  care_phase              VARCHAR(30),                    -- TODO(AT-007): add CHECK with the 7 catalogue stages
  diagnosis_period_band   VARCHAR(10)
                          CHECK (diagnosis_period_band IN ('<1 yr','1–2 yrs','3–5 yrs','>5 yrs')),
  diagnosis_year          SMALLINT
                          CHECK (diagnosis_year BETWEEN 1950 AND EXTRACT(YEAR FROM CURRENT_DATE)),
  facility_type           VARCHAR(20)
                          CHECK (facility_type IN ('Public hospital','Private clinic',
                                                   'Abroad','Prefer not to say')),
  fertility_info_interest BOOLEAN,
  health_consent_version  VARCHAR(10) NOT NULL,
  updated_at              TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE health_profile_treatments (
  user_pid        UUID NOT NULL REFERENCES health_profiles(user_pid) ON DELETE CASCADE,
  treatment_type  VARCHAR(20) NOT NULL
                  CHECK (treatment_type IN ('Surgery','Reconstruction','Chemotherapy',
                         'Radiotherapy','Hormone therapy','Targeted therapy',
                         'Immunotherapy','Prefer not to say')),
  PRIMARY KEY (user_pid, treatment_type)
);

CREATE TABLE health_checkins (
  checkin_id    UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  user_pid      UUID NOT NULL REFERENCES users(user_pid) ON DELETE CASCADE,
  checkin_date  DATE NOT NULL
);
CREATE INDEX idx_checkins_user_date ON health_checkins(user_pid, checkin_date);

CREATE TABLE checkin_side_effects (
  checkin_id   UUID NOT NULL REFERENCES health_checkins(checkin_id) ON DELETE CASCADE,
  side_effect  VARCHAR(25) NOT NULL,                      -- TODO(AT-073): add CHECK with the 11 catalogue values
  PRIMARY KEY (checkin_id, side_effect)
);

-- =====================================================================
-- CONTENT: kb_items (validated medical sheets)
-- =====================================================================
CREATE TABLE kb_items (
  content_id          VARCHAR(7) PRIMARY KEY
                      DEFAULT 'KB-' || lpad(nextval('kb_seq')::text, 4, '0')
                      CHECK (content_id ~ '^KB-[0-9]{4}$'),
  clinical_reviewer   VARCHAR(10) REFERENCES staff(staff_id) ON DELETE RESTRICT,  -- NULL while Draft
  superseded_by       VARCHAR(7)  REFERENCES kb_items(content_id) ON DELETE SET NULL,
  title               VARCHAR(200) NOT NULL,
  topic               VARCHAR(50) NOT NULL,               -- taxonomy to fix (Q-08)
  content_text        TEXT NOT NULL,
  language            VARCHAR(10) NOT NULL CHECK (language IN ('Darija','French','MSA')),
  source_type         VARCHAR(25) NOT NULL,               -- TODO(AT-044): add CHECK with the 5 catalogue values
  source_reference    TEXT NOT NULL,
  evidence_level      VARCHAR(20)
                      CHECK (evidence_level IN ('High','Moderate','Low','Expert opinion')),
  local_applicability VARCHAR(20)
                      CHECK (local_applicability IN ('Applies','Needs adaptation','Not applicable')),
  content_version     VARCHAR(10) NOT NULL CHECK (content_version ~ '^v[0-9]+\.[0-9]+$'),
  approval_status     VARCHAR(20) NOT NULL DEFAULT 'Draft'
                      CHECK (approval_status IN ('Draft','Clinically approved','Retired')),
  review_date         DATE,
  expiry_date         DATE,
  is_fictional        BOOLEAN NOT NULL DEFAULT TRUE,
  CONSTRAINT chk_review_if_approved
    CHECK (approval_status <> 'Clinically approved' OR
      (review_date IS NOT NULL AND expiry_date IS NOT NULL AND clinical_reviewer IS NOT NULL)),
  CONSTRAINT chk_expiry_after_review
    CHECK (expiry_date IS NULL OR review_date IS NULL OR expiry_date > review_date)
);

-- What the mobile app is allowed to see (M4): approved and not expired
CREATE VIEW v_kb_public AS
SELECT content_id, title, topic, content_text, language, source_type,
       source_reference, evidence_level, review_date, content_version, is_fictional, expiry_date
FROM kb_items
WHERE approval_status = 'Clinically approved'
  AND expiry_date >= CURRENT_DATE
  AND NOT EXISTS (SELECT 1 FROM kb_items replacement
    WHERE replacement.content_id = kb_items.superseded_by
      AND replacement.approval_status = 'Clinically approved');

-- =====================================================================
-- DIRECTORY: organisations
-- =====================================================================
CREATE TABLE organisations (
  org_id              VARCHAR(7) PRIMARY KEY
                      DEFAULT 'ORG-' || lpad(nextval('org_seq')::text, 3, '0')
                      CHECK (org_id ~ '^ORG-[0-9]{3}$'),
  org_name            VARCHAR(200) NOT NULL,
  service_type        VARCHAR(30) NOT NULL
                      CHECK (service_type IN ('Oncology','Psychological','Legal','Fertility',
                             'Financial','Peers','Prosthetics and wigs','Transport','CNAM support')),
                      -- TODO(AT-032): align the 9 labels with the catalogue spelling
  governorate         governorate_code NOT NULL,
  contact_phone       VARCHAR(20),
  address             TEXT,
  cost                VARCHAR(20) CHECK (cost IN ('Free','Covered by CNAM','Paid','Unknown')),
  verified_date       DATE NOT NULL,
  verification_method VARCHAR(25)
                      CHECK (verification_method IN ('Phone call','Site visit','Partner confirmation'))
);
CREATE INDEX idx_org_search ON organisations(governorate, service_type);

CREATE TABLE organisation_languages (
  org_id    VARCHAR(7)  NOT NULL REFERENCES organisations(org_id) ON DELETE CASCADE,
  language  VARCHAR(10) NOT NULL CHECK (language IN ('Darija','French','MSA')),
  PRIMARY KEY (org_id, language)
);

-- =====================================================================
-- CHAT: chat_sessions, messages, safety_events
-- =====================================================================
CREATE TABLE chat_sessions (
  session_id  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  user_pid    UUID NOT NULL REFERENCES users(user_pid) ON DELETE CASCADE,
  channel     VARCHAR(10) NOT NULL CHECK (channel IN ('App','Web','WhatsApp','Voice')),
  started_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
  ended_at    TIMESTAMPTZ,
  CONSTRAINT chk_session_end CHECK (ended_at IS NULL OR ended_at >= started_at)
);
CREATE INDEX idx_sessions_user ON chat_sessions(user_pid);

CREATE TABLE messages (
  message_id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  session_id          UUID NOT NULL REFERENCES chat_sessions(session_id) ON DELETE CASCADE,
  content_id          VARCHAR(7) REFERENCES kb_items(content_id) ON DELETE SET NULL,
  sender_role         VARCHAR(15) NOT NULL CHECK (sender_role IN ('User','AI','Human reviewer')),
  message_timestamp   TIMESTAMPTZ NOT NULL DEFAULT now(),
  message_text        TEXT NOT NULL,
  detected_language   VARCHAR(10) CHECK (detected_language IN ('Darija','French','MSA','Mixed')),
  topic_tag           VARCHAR(50),                        -- taxonomy to fix (Q-08)
  distress_flag       BOOLEAN NOT NULL DEFAULT FALSE,
  rephrase_flag       BOOLEAN NOT NULL DEFAULT FALSE,
  error_flag          BOOLEAN NOT NULL DEFAULT FALSE,
  response_latency_ms INTEGER CHECK (response_latency_ms >= 0),
  kb_version          VARCHAR(12) CHECK (kb_version ~ '^KB-[0-9]{8}$'),
  user_feedback       SMALLINT CHECK (user_feedback BETWEEN 1 AND 5)
);
CREATE INDEX idx_messages_session ON messages(session_id, message_timestamp);

CREATE TABLE safety_events (
  event_id         UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  user_pid         UUID REFERENCES users(user_pid) ON DELETE SET NULL,
  session_id       UUID REFERENCES chat_sessions(session_id) ON DELETE SET NULL,
  reviewer_id      VARCHAR(10) REFERENCES staff(staff_id) ON DELETE RESTRICT,   -- NULL until assigned
  org_id           VARCHAR(7)  REFERENCES organisations(org_id) ON DELETE SET NULL,
  trigger_type     VARCHAR(30) NOT NULL,                  -- TODO(AT-022): add CHECK with the 7 catalogue values
  severity         VARCHAR(10) NOT NULL CHECK (severity IN ('Low','Medium','High','Critical')),
  action_taken     VARCHAR(20)
                   CHECK (action_taken IN ('Resource shared','Human contacted','Referral','None needed')),
  event_status     VARCHAR(12) NOT NULL DEFAULT 'Open'
                   CHECK (event_status IN ('Open','In progress','Resolved','Closed')),
  flagged_at       TIMESTAMPTZ NOT NULL DEFAULT now(),
  resolved_at      TIMESTAMPTZ,                           -- resolution delay = resolved_at - flagged_at (computed, not stored)
  referral_outcome VARCHAR(10)
                   CHECK (referral_outcome IN ('Contacted','Attended','Declined','Unknown','N/A')),
  CONSTRAINT chk_resolved_after_flagged CHECK (resolved_at IS NULL OR resolved_at >= flagged_at)
);
CREATE INDEX idx_safety_queue ON safety_events(event_status, severity, flagged_at);

-- =====================================================================
-- GAME
-- =====================================================================
CREATE TABLE game_modules (
  module_id  VARCHAR(5) PRIMARY KEY
             DEFAULT 'GM-' || lpad(nextval('game_module_seq')::text, 2, '0')
             CHECK (module_id ~ '^GM-[0-9]{2}$'),
  title      VARCHAR(200) NOT NULL,
  topic      VARCHAR(50) NOT NULL,
  active     BOOLEAN NOT NULL DEFAULT TRUE
);

CREATE TABLE game_attempts (
  attempt_id         UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  user_pid           UUID NOT NULL REFERENCES users(user_pid) ON DELETE CASCADE,
  module_id          VARCHAR(5) NOT NULL REFERENCES game_modules(module_id) ON DELETE RESTRICT,
  attempt_number     SMALLINT NOT NULL CHECK (attempt_number >= 1),
  pre_score          SMALLINT CHECK (pre_score BETWEEN 0 AND 100),
  quiz_score         SMALLINT CHECK (quiz_score BETWEEN 0 AND 100),
  completion_status  VARCHAR(10) NOT NULL CHECK (completion_status IN ('Started','Completed')),
  completed_at       TIMESTAMPTZ,
  UNIQUE (user_pid, module_id, attempt_number),
  CONSTRAINT chk_completed_at CHECK (completion_status <> 'Completed' OR completed_at IS NOT NULL)
);

-- =====================================================================
-- SURVEY
-- =====================================================================
CREATE TABLE survey_responses (
  response_id                UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  user_pid                   UUID NOT NULL REFERENCES users(user_pid) ON DELETE CASCADE,
  consent_id                 VARCHAR(8) NOT NULL REFERENCES consents(consent_id) ON DELETE RESTRICT,
  survey_wave                VARCHAR(5) NOT NULL CHECK (survey_wave ~ '^W[0-9]+$'),
  survey_date                DATE NOT NULL,
  time_since_diagnosis_band  VARCHAR(10)
                             CHECK (time_since_diagnosis_band IN ('<1 yr','1–2 yrs','3–5 yrs','>5 yrs')),
  quality_of_life_score      NUMERIC(5,2),                -- computed by the validated tool (Q-09)
  chifaa_satisfaction        SMALLINT CHECK (chifaa_satisfaction BETWEEN 1 AND 5),
  open_comments              TEXT
);

CREATE TABLE survey_unmet_needs (
  response_id  UUID NOT NULL REFERENCES survey_responses(response_id) ON DELETE CASCADE,
  need         VARCHAR(15) NOT NULL
               CHECK (need IN ('Information','Emotional','Financial','Legal','Fertility','Practical','Other')),
  PRIMARY KEY (response_id, need)
);

CREATE TABLE survey_support_sources (
  response_id  UUID NOT NULL REFERENCES survey_responses(response_id) ON DELETE CASCADE,
  source       VARCHAR(15) NOT NULL
               CHECK (source IN ('Family','Peers','Association','Clinician','Online','CHIFAA')),
  PRIMARY KEY (response_id, source)
);

-- =====================================================================
-- DATA REQUESTS (kept as proof) and ACCESS LOG (append-only)
-- =====================================================================
CREATE TABLE data_requests (
  request_id      VARCHAR(7) PRIMARY KEY
                  DEFAULT 'REQ-' || lpad(nextval('request_seq')::text, 3, '0')
                  CHECK (request_id ~ '^REQ-[0-9]{3}$'),
  user_pid        UUID REFERENCES users(user_pid) ON DELETE SET NULL,
  handled_by      VARCHAR(10) REFERENCES staff(staff_id) ON DELETE RESTRICT,    -- NULL until assigned
  record_type     VARCHAR(25) NOT NULL
                  CHECK (record_type IN ('Access request','Rectification','Deletion request',
                                         'Consent withdrawal','Incident / breach')),
  received_at     DATE NOT NULL DEFAULT CURRENT_DATE,
  closed_at       DATE,
  outcome         TEXT,
  inpdp_notified  BOOLEAN NOT NULL DEFAULT FALSE,
  CONSTRAINT chk_closed_after_received CHECK (closed_at IS NULL OR closed_at >= received_at)
);

CREATE TABLE access_log (
  log_id       UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  staff_id     VARCHAR(10) NOT NULL REFERENCES staff(staff_id) ON DELETE RESTRICT,
  table_name   VARCHAR(50) NOT NULL,
  record_ref   VARCHAR(50) NOT NULL,                      -- pseudonymous reference only
  action       VARCHAR(10) NOT NULL CHECK (action IN ('Read','Export','Edit','Delete')),
  purpose      VARCHAR(20) NOT NULL
               CHECK (purpose IN ('Safety follow-up','Support','Analysis','Maintenance','Audit','Other')),
  accessed_at  TIMESTAMPTZ NOT NULL DEFAULT now()
);

-- Append-only: block UPDATE and DELETE
CREATE FUNCTION access_log_append_only() RETURNS trigger AS $$
BEGIN
  RAISE EXCEPTION 'access_log is append-only';
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER trg_access_log_no_update_delete
  BEFORE UPDATE OR DELETE ON access_log
  FOR EACH ROW EXECUTE FUNCTION access_log_append_only();

COMMIT;
